package com.example.recipeapp.domain.usecase;

import android.text.TextUtils;

import androidx.annotation.Nullable;

import com.example.recipeapp.domain.model.RecipeIngredient;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Dinamičko skaliranje količina sastojaka bez izmene originalnog recepta u bazi (tačka 4).
 */
public final class RecipeScalingCalculator {
    private static final DecimalFormat NUMBER_FORMAT;

    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        NUMBER_FORMAT = new DecimalFormat("0.##", symbols);
    }

    private RecipeScalingCalculator() {
    }

    @Nullable
    public static Double scaleQuantity(@Nullable Double originalQuantity, int originalServings, int targetServings) {
        if (originalQuantity == null) return null;
        int base = Math.max(1, originalServings);
        int target = Math.max(1, targetServings);
        double factor = (double) target / (double) base;
        return originalQuantity * factor;
    }

    public static String formatQuantity(@Nullable Double quantity) {
        if (quantity == null) return "";
        return NUMBER_FORMAT.format(quantity);
    }

    public static String formatIngredientDisplay(RecipeIngredient ing, int originalServings, int targetServings) {
        StringBuilder sb = new StringBuilder();
        Double scaled = scaleQuantity(ing.getQuantity(), originalServings, targetServings);

        if (scaled != null) {
            sb.append(formatQuantity(scaled));
            if (!TextUtils.isEmpty(ing.getUnit())) {
                sb.append(" ").append(ing.getUnit());
            }
            sb.append(" ");
        }

        sb.append(ing.getName() != null ? ing.getName() : "");

        if (ing.isBranded() && !TextUtils.isEmpty(ing.getBrand())) {
            sb.append(" [").append(ing.getBrand()).append("]");
        }

        if (scaled == null) {
            String note = !TextUtils.isEmpty(ing.getQuantityNote()) ? ing.getQuantityNote() : "po ukusu";
            sb.append(" (").append(note).append(")");
        } else if (!TextUtils.isEmpty(ing.getQuantityNote())) {
            sb.append(" (").append(ing.getQuantityNote()).append(")");
        }

        return sb.toString().trim();
    }
}
