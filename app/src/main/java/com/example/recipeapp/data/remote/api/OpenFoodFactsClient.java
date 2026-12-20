package com.example.recipeapp.data.remote.api;

import android.content.Context;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.local.AppDatabase;
import com.example.recipeapp.data.local.entity.CachedIngredientEntity;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Klijent za Open Food Facts API (tačka 10.1) sa parsiranjem količine/jedinice
 * i fallback-om na lokalni katalog (korisno offline ili za domaće test bar-kodove).
 */
public final class OpenFoodFactsClient {
    private static final String BASE_URL = "https://world.openfoodfacts.org/";
    private static final Pattern QTY_PATTERN = Pattern.compile("([0-9]+(?:[.,][0-9]+)?)\\s*([a-zA-Z]+)?");

    private static volatile OpenFoodFactsApi apiInstance;

    public static class ScannedProduct {
        public String barcode;
        public String name;
        public String brand;
        @Nullable
        public Double packageQuantity;
        public String unit;
        public boolean fromOpenFoodFacts;
    }

    private OpenFoodFactsClient() {
    }

    private static OpenFoodFactsApi getApi() {
        if (apiInstance == null) {
            synchronized (OpenFoodFactsClient.class) {
                if (apiInstance == null) {
                    OkHttpClient client = new OkHttpClient.Builder()
                            .connectTimeout(10, TimeUnit.SECONDS)
                            .readTimeout(10, TimeUnit.SECONDS)
                            .addInterceptor(chain -> {
                                Request req = chain.request().newBuilder()
                                        .header("User-Agent", "KuvaricaAndroidApp/1.0 (SIIT-Project)")
                                        .build();
                                return chain.proceed(req);
                            })
                            .build();

                    Retrofit retrofit = new Retrofit.Builder()
                            .baseUrl(BASE_URL)
                            .client(client)
                            .addConverterFactory(GsonConverterFactory.create())
                            .build();
                    apiInstance = retrofit.create(OpenFoodFactsApi.class);
                }
            }
        }
        return apiInstance;
    }

    public static void lookupBarcode(Context context, String barcodeRaw, ResultCallback<ScannedProduct> callback) {
        String barcode = barcodeRaw != null ? barcodeRaw.trim() : "";
        if (TextUtils.isEmpty(barcode)) {
            callback.onError("Unesite ispravan bar-kod.");
            return;
        }

        getApi().getProduct(barcode).enqueue(new Callback<OpenFoodFactsResponse>() {
            @Override
            public void onResponse(@NonNull Call<OpenFoodFactsResponse> call,
                                   @NonNull Response<OpenFoodFactsResponse> response) {
                if (response.isSuccessful() && response.body() != null
                        && response.body().status == 1 && response.body().product != null) {
                    OpenFoodFactsResponse.ProductDto p = response.body().product;
                    ScannedProduct sp = new ScannedProduct();
                    sp.barcode = barcode;
                    sp.name = firstNonEmpty(p.productNameSr, p.productName, p.genericName, "");
                    sp.brand = p.brands != null ? p.brands.trim() : "";
                    sp.fromOpenFoodFacts = true;
                    parseQuantityAndUnit(p, sp);

                    if (!TextUtils.isEmpty(sp.name)) {
                        callback.onSuccess(sp);
                        return;
                    }
                }
                tryLocalCatalogFallback(context, barcode, callback);
            }

            @Override
            public void onFailure(@NonNull Call<OpenFoodFactsResponse> call, @NonNull Throwable t) {
                tryLocalCatalogFallback(context, barcode, callback);
            }
        });
    }

    private static void tryLocalCatalogFallback(Context context, String barcode, ResultCallback<ScannedProduct> callback) {
        AppDatabase.IO_EXECUTOR.execute(() -> {
            List<CachedIngredientEntity> all = AppDatabase.getInstance(context).cachedIngredientDao().getAllSync();
            for (CachedIngredientEntity e : all) {
                if (barcode.equals(e.barcode)) {
                    ScannedProduct sp = new ScannedProduct();
                    sp.barcode = barcode;
                    sp.name = e.name;
                    sp.brand = e.brand != null ? e.brand : "";
                    sp.packageQuantity = 1.0;
                    sp.unit = e.defaultUnit;
                    sp.fromOpenFoodFacts = false;
                    callback.onSuccess(sp);
                    return;
                }
            }
            callback.onError("NOT_FOUND");
        });
    }

    private static void parseQuantityAndUnit(OpenFoodFactsResponse.ProductDto dto, ScannedProduct out) {
        out.unit = "kom";
        if (!TextUtils.isEmpty(dto.productQuantity)) {
            try {
                out.packageQuantity = Double.parseDouble(dto.productQuantity.replace(",", ".").trim());
                if (!TextUtils.isEmpty(dto.productQuantityUnit)) {
                    out.unit = dto.productQuantityUnit.trim().toLowerCase();
                }
                return;
            } catch (NumberFormatException ignored) {
            }
        }
        if (!TextUtils.isEmpty(dto.quantityRaw)) {
            Matcher m = QTY_PATTERN.matcher(dto.quantityRaw);
            if (m.find()) {
                try {
                    out.packageQuantity = Double.parseDouble(m.group(1).replace(",", "."));
                    if (m.group(2) != null && !m.group(2).isEmpty()) {
                        out.unit = m.group(2).toLowerCase();
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
    }

    private static String firstNonEmpty(String... vals) {
        for (String v : vals) {
            if (!TextUtils.isEmpty(v) && !TextUtils.isEmpty(v.trim())) {
                return v.trim();
            }
        }
        return "";
    }
}
