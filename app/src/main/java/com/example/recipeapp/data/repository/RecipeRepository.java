package com.example.recipeapp.data.repository;

import android.text.TextUtils;

import com.example.recipeapp.core.util.FirebaseGuard;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.remote.firebase.FirestoreCollections;
import com.example.recipeapp.data.remote.firebase.SeedDataManager;
import com.example.recipeapp.domain.model.PreparationStep;
import com.example.recipeapp.domain.model.Recipe;
import com.example.recipeapp.domain.model.RecipeIngredient;
import com.example.recipeapp.domain.usecase.AllergenResolver;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class RecipeRepository {

    public void getAllRecipes(ResultCallback<List<Recipe>> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onSuccess(SeedDataManager.buildSeedRecipes());
            return;
        }
        db.collection(FirestoreCollections.RECIPES)
                .get()
                .addOnSuccessListener(query -> {
                    List<Recipe> list = new ArrayList<>();
                    if (query != null) {
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            Recipe r = doc.toObject(Recipe.class);
                            if (r != null && !r.isDeleted()) {
                                if (TextUtils.isEmpty(r.getId())) r.setId(doc.getId());
                                list.add(r);
                            }
                        }
                    }
                    if (list.isEmpty()) {
                        list.addAll(SeedDataManager.buildSeedRecipes());
                    }
                    list.sort((a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> callback.onSuccess(SeedDataManager.buildSeedRecipes()));
    }

    public void getRecipeById(String recipeId, ResultCallback<Recipe> callback) {
        if (TextUtils.isEmpty(recipeId)) {
            callback.onError("Neispravan ID recepta.");
            return;
        }
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            for (Recipe r : SeedDataManager.buildSeedRecipes()) {
                if (recipeId.equals(r.getId())) {
                    callback.onSuccess(r);
                    return;
                }
            }
            callback.onError("Recept nije pronađen.");
            return;
        }
        db.collection(FirestoreCollections.RECIPES)
                .document(recipeId)
                .get()
                .addOnSuccessListener(doc -> {
                    Recipe r = doc != null ? doc.toObject(Recipe.class) : null;
                    if (r == null || r.isDeleted()) {
                        Recipe fallback = findSeedRecipe(recipeId);
                        if (fallback != null) {
                            callback.onSuccess(fallback);
                        } else {
                            callback.onError("Recept nije pronađen ili je uklonjen.");
                        }
                    } else {
                        if (TextUtils.isEmpty(r.getId())) r.setId(doc.getId());
                        callback.onSuccess(r);
                    }
                })
                .addOnFailureListener(e -> {
                    Recipe fallback = findSeedRecipe(recipeId);
                    if (fallback != null) {
                        callback.onSuccess(fallback);
                    } else {
                        callback.onError("Greška pri učitavanju recepta: " + e.getMessage());
                    }
                });
    }

    private Recipe findSeedRecipe(String recipeId) {
        for (Recipe r : SeedDataManager.buildSeedRecipes()) {
            if (recipeId.equals(r.getId())) return r;
        }
        return null;
    }

    public void getModificationsForRecipe(String originalRecipeId, ResultCallback<List<Recipe>> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onSuccess(new ArrayList<>());
            return;
        }
        db.collection(FirestoreCollections.RECIPES)
                .whereEqualTo("originalRecipeId", originalRecipeId)
                .get()
                .addOnSuccessListener(query -> {
                    List<Recipe> list = new ArrayList<>();
                    if (query != null) {
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            Recipe r = doc.toObject(Recipe.class);
                            if (r != null && !r.isDeleted()) {
                                if (TextUtils.isEmpty(r.getId())) r.setId(doc.getId());
                                list.add(r);
                            }
                        }
                    }
                    list.sort((a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> callback.onError("Greška pri učitavanju modifikacija: " + e.getMessage()));
    }

    public void createRecipe(Recipe recipe, ResultCallback<Recipe> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije povezan.");
            return;
        }
        String id = TextUtils.isEmpty(recipe.getId()) ? UUID.randomUUID().toString() : recipe.getId();
        recipe.setId(id);
        long now = System.currentTimeMillis();
        recipe.setCreatedAt(now);
        recipe.setUpdatedAt(now);
        recipe.setDeleted(false);
        populateDerivedFields(recipe);

        db.collection(FirestoreCollections.RECIPES)
                .document(id)
                .set(recipe)
                .addOnSuccessListener(unused -> {
                    if (!TextUtils.isEmpty(recipe.getAuthorId())) {
                        db.collection(FirestoreCollections.USERS)
                                .document(recipe.getAuthorId())
                                .update("publishedRecipesCount", FieldValue.increment(1));
                    }
                    callback.onSuccess(recipe);
                })
                .addOnFailureListener(e -> callback.onError("Greška pri čuvanju recepta: " + e.getMessage()));
    }

    public void updateRecipe(Recipe recipe, ResultCallback<Recipe> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije povezan.");
            return;
        }
        if (TextUtils.isEmpty(recipe.getId())) {
            callback.onError("Nedostaje ID recepta za izmenu.");
            return;
        }
        recipe.setUpdatedAt(System.currentTimeMillis());
        populateDerivedFields(recipe);

        db.collection(FirestoreCollections.RECIPES)
                .document(recipe.getId())
                .set(recipe)
                .addOnSuccessListener(unused -> callback.onSuccess(recipe))
                .addOnFailureListener(e -> callback.onError("Greška pri izmeni recepta: " + e.getMessage()));
    }

    public void deleteRecipe(Recipe recipe, ResultCallback<Void> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije povezan.");
            return;
        }
        db.collection(FirestoreCollections.RECIPES)
                .document(recipe.getId())
                .update("deleted", true, "updatedAt", System.currentTimeMillis())
                .addOnSuccessListener(unused -> {
                    if (!TextUtils.isEmpty(recipe.getAuthorId())) {
                        db.collection(FirestoreCollections.USERS)
                                .document(recipe.getAuthorId())
                                .update("publishedRecipesCount", FieldValue.increment(-1));
                    }
                    callback.onSuccess(null);
                })
                .addOnFailureListener(e -> callback.onError("Greška pri brisanju recepta: " + e.getMessage()));
    }

    /**
     * Popunjava izvedena polja pre čuvanja: alergene (iz namirnica), ID-eve namirnica,
     * tipove pripreme (iz koraka), redosled koraka i titleLower.
     */
    private void populateDerivedFields(Recipe recipe) {
        recipe.setTitle(recipe.getTitle()); // postavlja i titleLower
        recipe.setAllergenIds(AllergenResolver.resolveFromIngredients(recipe.getIngredients()));

        List<String> ingIds = new ArrayList<>();
        for (RecipeIngredient ing : recipe.getIngredients()) {
            if (!TextUtils.isEmpty(ing.getIngredientId())) {
                ingIds.add(ing.getIngredientId());
            }
        }
        recipe.setIngredientIds(ingIds);

        Set<String> prepTypes = new LinkedHashSet<>();
        int sumStepMinutes = 0;
        List<PreparationStep> steps = recipe.getSteps();
        for (int i = 0; i < steps.size(); i++) {
            PreparationStep s = steps.get(i);
            s.setOrder(i + 1);
            if (!TextUtils.isEmpty(s.getPrepType())) {
                prepTypes.add(s.getPrepType());
            }
            if (s.getDurationMinutes() != null && s.getDurationMinutes() > 0) {
                sumStepMinutes += s.getDurationMinutes();
            }
        }
        recipe.setPrepTypes(new ArrayList<>(prepTypes));
        if (recipe.getTotalPrepTimeMinutes() <= 0 && sumStepMinutes > 0) {
            recipe.setTotalPrepTimeMinutes(sumStepMinutes);
        }
    }
}
