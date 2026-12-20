package com.example.recipeapp.domain.usecase;

import java.util.HashSet;
import java.util.Set;

/**
 * Kriterijumi za osnovnu, naprednu pretragu i pretragu po dostupnim namirnicama (tačke 6 i 6.1).
 */
public class RecipeSearchFilter {
    public String query = "";
    public String mealTypeId = null;
    public String dishTypeId = null;
    public String dietTypeId = null;
    public String prepType = null;

    public Integer minPrepMinutes = null;
    public Integer maxPrepMinutes = null;

    public final Set<String> excludedAllergenIds = new HashSet<>();

    // Tačka 6.1: Pretraga na osnovu dostupnih namirnica
    public boolean filterByIngredients = false;
    public final Set<String> availableIngredientIds = new HashSet<>();
    public final Set<String> availableIngredientNamesLower = new HashSet<>();
    public int maxMissingIngredients = 2;

    public boolean hasActiveFilters() {
        return (mealTypeId != null && !mealTypeId.isEmpty())
                || (dishTypeId != null && !dishTypeId.isEmpty())
                || (dietTypeId != null && !dietTypeId.isEmpty())
                || (prepType != null && !prepType.isEmpty())
                || minPrepMinutes != null
                || maxPrepMinutes != null
                || !excludedAllergenIds.isEmpty()
                || filterByIngredients;
    }

    public void clearAllFilters() {
        mealTypeId = null;
        dishTypeId = null;
        dietTypeId = null;
        prepType = null;
        minPrepMinutes = null;
        maxPrepMinutes = null;
        excludedAllergenIds.clear();
        filterByIngredients = false;
        availableIngredientIds.clear();
        availableIngredientNamesLower.clear();
        maxMissingIngredients = 2;
    }
}
