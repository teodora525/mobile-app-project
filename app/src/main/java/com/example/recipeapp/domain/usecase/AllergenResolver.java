package com.example.recipeapp.domain.usecase;

import com.example.recipeapp.domain.model.RecipeIngredient;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Automatski određuje listu prisutnih alergena na osnovu izabranih namirnica u receptu.
 */
public final class AllergenResolver {
    private AllergenResolver() {
    }

    public static List<String> resolveFromIngredients(List<RecipeIngredient> ingredients) {
        Set<String> uniqueAllergens = new LinkedHashSet<>();
        if (ingredients != null) {
            for (RecipeIngredient item : ingredients) {
                if (item != null && item.getAllergenIds() != null) {
                    for (String allergenId : item.getAllergenIds()) {
                        if (allergenId != null && !allergenId.trim().isEmpty()) {
                            uniqueAllergens.add(allergenId.trim());
                        }
                    }
                }
            }
        }
        return new ArrayList<>(uniqueAllergens);
    }
}
