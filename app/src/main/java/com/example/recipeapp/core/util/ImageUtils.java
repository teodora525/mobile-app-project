package com.example.recipeapp.core.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Base64;
import android.widget.ImageView;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * Pomoćna klasa za kompresiju slika u Base64 data-URI (besplatan Firebase Spark plan bez Blaze Storage-a)
 * i učitavanje URL-ova / URI-ja / Base64 slika pomoću Glide-a.
 */
public final class ImageUtils {
    private static final String DATA_URI_PREFIX = "data:image/jpeg;base64,";
    private static final int MAX_DIMENSION = 600;
    private static final int JPEG_QUALITY = 65;

    private ImageUtils() {
    }

    @Nullable
    public static String uriToBase64DataUri(Context context, Uri uri) {
        try (InputStream is = context.getContentResolver().openInputStream(uri)) {
            if (is == null) return null;
            Bitmap original = BitmapFactory.decodeStream(is);
            if (original == null) return null;

            Bitmap scaled = scaleDown(original, MAX_DIMENSION);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, baos);
            if (scaled != original) {
                scaled.recycle();
            }
            original.recycle();

            String encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
            return DATA_URI_PREFIX + encoded;
        } catch (Exception e) {
            return null;
        }
    }

    private static Bitmap scaleDown(Bitmap bitmap, int maxDim) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        if (width <= maxDim && height <= maxDim) {
            return bitmap;
        }
        float ratio = Math.min((float) maxDim / width, (float) maxDim / height);
        int newW = Math.max(1, Math.round(width * ratio));
        int newH = Math.max(1, Math.round(height * ratio));
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true);
    }

    public static void loadImage(ImageView imageView, @Nullable String source, @DrawableRes int placeholderRes) {
        if (TextUtils.isEmpty(source)) {
            imageView.setImageResource(placeholderRes);
            return;
        }
        if (source.startsWith("data:image")) {
            int commaIdx = source.indexOf(',');
            if (commaIdx > 0 && commaIdx + 1 < source.length()) {
                try {
                    byte[] bytes = Base64.decode(source.substring(commaIdx + 1), Base64.DEFAULT);
                    Glide.with(imageView.getContext())
                            .asBitmap()
                            .load(bytes)
                            .placeholder(placeholderRes)
                            .error(placeholderRes)
                            .centerCrop()
                            .into(imageView);
                    return;
                } catch (IllegalArgumentException ignored) {
                    imageView.setImageResource(placeholderRes);
                    return;
                }
            }
        }
        Glide.with(imageView.getContext())
                .load(source)
                .placeholder(placeholderRes)
                .error(placeholderRes)
                .centerCrop()
                .into(imageView);
    }
}
