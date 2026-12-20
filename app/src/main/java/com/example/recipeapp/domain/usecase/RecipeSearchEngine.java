package com.example.recipeapp.domain.usecase;

import android.text.TextUtils;

import com.example.recipeapp.domain.model.Recipe;
import com.example.recipeapp.domain.model.RecipeIngredient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Kombinovana pretraga i analiza dostupnih namirnica (tačke 6 i 6.1).
 */
public final class RecipeSearchEngine {

    public static class SearchResult {
        public final List<Recipe> recipes;
        public final Map<String, Integer> missingCounts;

        public SearchResult(List<Recipe> recipes, Map<String, Integer> missingCounts) {
            this.recipes = recipes;
            this.missingCounts = missingCounts;
        }
    }

    private RecipeSearchEngine() {
    }

    public static SearchResult search(List<Recipe> allRecipes, RecipeSearchFilter filter) {
        List<Recipe> matched = new ArrayList<>();
        Map<String, Integer> missingMap = new HashMap<>();
        if (allRecipes == null) {
            return new SearchResult(matched, missingMap);
        }

        String q = filter.query != null ? filter.query.trim().toLowerCase() : "";

        for (Recipe r : allRecipes) {
            if (r == null || r.isDeleted()) continue;

            // 1. Pretraga po nazivu
            if (!q.isEmpty()) {
                String title = r.getTitle() != null ? r.getTitle().toLowerCase() : "";
                if (!title.contains(q)) continue;
            }

            // 2. Tip obroka, jela, ishrane
            if (!TextUtils.isEmpty(filter.mealTypeId) && !filter.mealTypeId.equals(r.getMealTypeId())) {
                continue;
            }
            if (!TextUtils.isEmpty(filter.dishTypeId) && !filter.dishTypeId.equals(r.getDishTypeId())) {
                continue;
            }
            if (!TextUtils.isEmpty(filter.dietTypeId) && !filter.dietTypeId.equals(r.getDietTypeId())) {
                continue;
            }

            // 3. Tip pripreme
            if (!TextUtils.isEmpty(filter.prepType)) {
                boolean hasPrep = false;
                for (String pt : r.getPrepTypes()) {
                    if (filter.prepType.equalsIgnoreCase(pt)) {
                        hasPrep = true;
                        break;
                    }
                }
                if (!hasPrep) continue;
            }

            // 4. Vreme pripreme (opseg min - max u minutima)
            int prepMin = r.getTotalPrepTimeMinutes();
            if (filter.minPrepMinutes != null && prepMin < filter.minPrepMinutes) {
                continue;
            }
            if (filter.maxPrepMinutes != null && prepMin > filter.maxPrepMinutes) {
                continue;
            }

            // 5. Alergeni — filtrira jela koja ih NE sadrže
            if (!filter.excludedAllergenIds.isEmpty()) {
                boolean containsForbidden = false;
                for (String allergen : r.getAllergenIds()) {
                    if (filter.excludedAllergenIds.contains(allergen)) {
                        containsForbidden = true;
                        break;
                    }
                }
                if (containsForbidden) continue;
            }

            // 6. Dostupne namirnice (6.1)
            if (filter.filterByIngredients) {
                int missing = countMissingIngredients(r, filter);
                if (missing > filter.maxMissingIngredients) {
                    continue;
                }
                missingMap.put(r.getId(), missing);
            }

            matched.add(r);
        }

        if (filter.filterByIngredients) {
            matched.sort((a, b) -> {
                int ma = missingMap.containsKey(a.getId()) ? missingMap.get(a.getId()) : Integer.MAX_VALUE;
                int mb = missingMap.containsKey(b.getId()) ? missingMap.get(b.getId()) : Integer.MAX_VALUE;
                int cmp = Integer.compare(ma, mb);
                if (cmp != 0) return cmp;
                return Double.compare(b.getAverageRating(), a.getAverageRating());
            });
        } else {
            matched.sort((a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
        }

        return new SearchResult(matched, missingMap);
    }

    public static int countMissingIngredients(Recipe recipe, RecipeSearchFilter filter) {
        int missing = 0;
        Set<String> seenKeys = new HashSet<>();
        for (RecipeIngredient ing : recipe.getIngredients()) {
            if (ing == null) continue;
            String id = ing.getIngredientId() != null ? ing.getIngredientId().trim() : "";
            String nameLower = ing.getName() != null ? ing.getName().trim().toLowerCase() : "";
            String dedupKey = !id.isEmpty() ? id : nameLower;
            if (dedupKey.isEmpty() || !seenKeys.add(dedupKey)) continue;

            boolean haveIt = (!id.isEmpty() && filter.availableIngredientIds.contains(id))
                    || (!nameLower.isEmpty() && filter.availableIngredientNamesLower.contains(nameLower));
            if (!haveIt) {
                missing++;
            }
        }
        return missing;
    }
}
