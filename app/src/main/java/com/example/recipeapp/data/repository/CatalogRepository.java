package com.example.recipeapp.data.repository;

import android.content.Context;
import android.text.TextUtils;

import com.example.recipeapp.core.util.FirebaseGuard;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.local.AppDatabase;
import com.example.recipeapp.data.local.entity.CachedIngredientEntity;
import com.example.recipeapp.data.remote.firebase.FirestoreCollections;
import com.example.recipeapp.data.remote.firebase.SeedDataManager;
import com.example.recipeapp.domain.model.Ingredient;
import com.example.recipeapp.domain.model.LookupItem;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Učitava predefinisane šifarnike (tipove, kategorije, alergene i katalog namirnica)
 * iz Firestore-a sa automatskim fallback-om na Room keš i seed podatke.
 */
public class CatalogRepository {

    public void getLookupItems(String collection, List<LookupItem> fallback, ResultCallback<List<LookupItem>> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onSuccess(new ArrayList<>(fallback));
            return;
        }
        db.collection(collection)
                .get()
                .addOnSuccessListener(query -> {
                    List<LookupItem> result = new ArrayList<>();
                    if (query != null) {
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            LookupItem item = doc.toObject(LookupItem.class);
                            if (item != null) {
                                if (TextUtils.isEmpty(item.getId())) item.setId(doc.getId());
                                result.add(item);
                            }
                        }
                    }
                    if (result.isEmpty()) {
                        result.addAll(fallback);
                    } else {
                        result.sort((a, b) -> a.toString().compareToIgnoreCase(b.toString()));
                    }
                    callback.onSuccess(result);
                })
                .addOnFailureListener(e -> callback.onSuccess(new ArrayList<>(fallback)));
    }

    public void getAllergens(ResultCallback<List<LookupItem>> callback) {
        getLookupItems(FirestoreCollections.ALLERGENS, SeedDataManager.buildAllergens(), callback);
    }

    public void getMealTypes(ResultCallback<List<LookupItem>> callback) {
        getLookupItems(FirestoreCollections.MEAL_TYPES, SeedDataManager.buildMealTypes(), callback);
    }

    public void getDishTypes(ResultCallback<List<LookupItem>> callback) {
        getLookupItems(FirestoreCollections.DISH_TYPES, SeedDataManager.buildDishTypes(), callback);
    }

    public void getDietTypes(ResultCallback<List<LookupItem>> callback) {
        getLookupItems(FirestoreCollections.DIET_TYPES, SeedDataManager.buildDietTypes(), callback);
    }

    public void getIngredients(Context context, ResultCallback<List<Ingredient>> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            loadLocalIngredients(context, callback);
            return;
        }
        db.collection(FirestoreCollections.INGREDIENTS)
                .get()
                .addOnSuccessListener(query -> {
                    List<Ingredient> result = new ArrayList<>();
                    if (query != null) {
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            Ingredient ing = doc.toObject(Ingredient.class);
                            if (ing != null) {
                                if (TextUtils.isEmpty(ing.getId())) ing.setId(doc.getId());
                                result.add(ing);
                            }
                        }
                    }
                    if (result.isEmpty()) {
                        loadLocalIngredients(context, callback);
                    } else {
                        result.sort((a, b) -> safeStr(a.getName()).compareToIgnoreCase(safeStr(b.getName())));
                        cacheIngredientsLocally(context, result);
                        callback.onSuccess(result);
                    }
                })
                .addOnFailureListener(e -> loadLocalIngredients(context, callback));
    }

    private void loadLocalIngredients(Context context, ResultCallback<List<Ingredient>> callback) {
        AppDatabase.IO_EXECUTOR.execute(() -> {
            List<CachedIngredientEntity> cached = AppDatabase.getInstance(context).cachedIngredientDao().getAllSync();
            List<Ingredient> list = new ArrayList<>();
            if (cached != null && !cached.isEmpty()) {
                for (CachedIngredientEntity e : cached) {
                    List<String> allergens = TextUtils.isEmpty(e.allergenIdsCsv)
                            ? Collections.emptyList()
                            : Arrays.asList(e.allergenIdsCsv.split(","));
                    list.add(new Ingredient(
                            e.id, e.name, e.categoryId, e.categoryName,
                            e.defaultUnit, e.allowOptionalQuantity, e.type,
                            e.brand, e.barcode, new ArrayList<>(allergens)
                    ));
                }
            } else {
                list.addAll(SeedDataManager.buildSeedIngredients());
            }
            list.sort((a, b) -> safeStr(a.getName()).compareToIgnoreCase(safeStr(b.getName())));
            callback.onSuccess(list);
        });
    }

    private void cacheIngredientsLocally(Context context, List<Ingredient> ingredients) {
        AppDatabase.IO_EXECUTOR.execute(() -> {
            List<CachedIngredientEntity> entities = new ArrayList<>();
            for (Ingredient ing : ingredients) {
                CachedIngredientEntity e = new CachedIngredientEntity();
                e.id = ing.getId();
                e.name = safeStr(ing.getName());
                e.nameLower = e.name.toLowerCase();
                e.categoryId = safeStr(ing.getCategoryId());
                e.categoryName = safeStr(ing.getCategoryName());
                e.defaultUnit = safeStr(ing.getDefaultUnit());
                e.allowOptionalQuantity = ing.isAllowOptionalQuantity();
                e.type = safeStr(ing.getType());
                e.brand = ing.getBrand();
                e.barcode = ing.getBarcode();
                e.allergenIdsCsv = TextUtils.join(",", ing.getAllergenIds());
                entities.add(e);
            }
            AppDatabase.getInstance(context).cachedIngredientDao().upsertAll(entities);
        });
    }

    public static Map<String, String> buildDefaultAllergenNameMap() {
        Map<String, String> map = new HashMap<>();
        for (LookupItem item : SeedDataManager.buildAllergens()) {
            map.put(item.getId(), item.getName());
        }
        return map;
    }

    private static String safeStr(String s) {
        return s != null ? s : "";
    }
}
