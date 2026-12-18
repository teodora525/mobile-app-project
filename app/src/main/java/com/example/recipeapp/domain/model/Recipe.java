package com.example.recipeapp.domain.model;

import java.util.ArrayList;
import java.util.List;

public class Recipe {
    private String id;
    private String title;
    private String titleLower;
    private String authorId;
    private String authorUsername;
    private String authorRegion;

    private String mealTypeId;
    private String mealTypeName;
    private String dishTypeId;
    private String dishTypeName;
    private String dietTypeId;
    private String dietTypeName;

    private List<String> allergenIds = new ArrayList<>();
    private List<String> prepTypes = new ArrayList<>();
    private List<String> ingredientIds = new ArrayList<>();

    private int servings = 4;
    private int totalPrepTimeMinutes;
    private String mainImageUrl;
    private List<String> additionalImageUrls = new ArrayList<>();
    private String videoUrl;

    private String originCountry;
    private String originRegion;
    private String originCity;
    private String story;

    private List<RecipeIngredient> ingredients = new ArrayList<>();
    private List<PreparationStep> steps = new ArrayList<>();

    // Modifikacija postojećeg recepta (fork)
    private String originalRecipeId;
    private String originalRecipeTitle;
    private String modificationExplanation;

    private double averageRating;
    private int ratingCount;
    private long createdAt;
    private long updatedAt;
    private boolean deleted;

    public Recipe() {
    }

    public boolean isModification() {
        return originalRecipeId != null && !originalRecipeId.isEmpty();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) {
        this.title = title;
        this.titleLower = title != null ? title.toLowerCase() : "";
    }

    public String getTitleLower() { return titleLower; }
    public void setTitleLower(String titleLower) { this.titleLower = titleLower; }

    public String getAuthorId() { return authorId; }
    public void setAuthorId(String authorId) { this.authorId = authorId; }

    public String getAuthorUsername() { return authorUsername; }
    public void setAuthorUsername(String authorUsername) { this.authorUsername = authorUsername; }

    public String getAuthorRegion() { return authorRegion; }
    public void setAuthorRegion(String authorRegion) { this.authorRegion = authorRegion; }

    public String getMealTypeId() { return mealTypeId; }
    public void setMealTypeId(String mealTypeId) { this.mealTypeId = mealTypeId; }

    public String getMealTypeName() { return mealTypeName; }
    public void setMealTypeName(String mealTypeName) { this.mealTypeName = mealTypeName; }

    public String getDishTypeId() { return dishTypeId; }
    public void setDishTypeId(String dishTypeId) { this.dishTypeId = dishTypeId; }

    public String getDishTypeName() { return dishTypeName; }
    public void setDishTypeName(String dishTypeName) { this.dishTypeName = dishTypeName; }

    public String getDietTypeId() { return dietTypeId; }
    public void setDietTypeId(String dietTypeId) { this.dietTypeId = dietTypeId; }

    public String getDietTypeName() { return dietTypeName; }
    public void setDietTypeName(String dietTypeName) { this.dietTypeName = dietTypeName; }

    public List<String> getAllergenIds() {
        if (allergenIds == null) allergenIds = new ArrayList<>();
        return allergenIds;
    }
    public void setAllergenIds(List<String> allergenIds) { this.allergenIds = allergenIds; }

    public List<String> getPrepTypes() {
        if (prepTypes == null) prepTypes = new ArrayList<>();
        return prepTypes;
    }
    public void setPrepTypes(List<String> prepTypes) { this.prepTypes = prepTypes; }

    public List<String> getIngredientIds() {
        if (ingredientIds == null) ingredientIds = new ArrayList<>();
        return ingredientIds;
    }
    public void setIngredientIds(List<String> ingredientIds) { this.ingredientIds = ingredientIds; }

    public int getServings() { return servings; }
    public void setServings(int servings) { this.servings = servings; }

    public int getTotalPrepTimeMinutes() { return totalPrepTimeMinutes; }
    public void setTotalPrepTimeMinutes(int totalPrepTimeMinutes) { this.totalPrepTimeMinutes = totalPrepTimeMinutes; }

    public String getMainImageUrl() { return mainImageUrl; }
    public void setMainImageUrl(String mainImageUrl) { this.mainImageUrl = mainImageUrl; }

    public List<String> getAdditionalImageUrls() {
        if (additionalImageUrls == null) additionalImageUrls = new ArrayList<>();
        return additionalImageUrls;
    }
    public void setAdditionalImageUrls(List<String> additionalImageUrls) { this.additionalImageUrls = additionalImageUrls; }

    public String getVideoUrl() { return videoUrl; }
    public void setVideoUrl(String videoUrl) { this.videoUrl = videoUrl; }

    public String getOriginCountry() { return originCountry; }
    public void setOriginCountry(String originCountry) { this.originCountry = originCountry; }

    public String getOriginRegion() { return originRegion; }
    public void setOriginRegion(String originRegion) { this.originRegion = originRegion; }

    public String getOriginCity() { return originCity; }
    public void setOriginCity(String originCity) { this.originCity = originCity; }

    public String getStory() { return story; }
    public void setStory(String story) { this.story = story; }

    public List<RecipeIngredient> getIngredients() {
        if (ingredients == null) ingredients = new ArrayList<>();
        return ingredients;
    }
    public void setIngredients(List<RecipeIngredient> ingredients) { this.ingredients = ingredients; }

    public List<PreparationStep> getSteps() {
        if (steps == null) steps = new ArrayList<>();
        return steps;
    }
    public void setSteps(List<PreparationStep> steps) { this.steps = steps; }

    public String getOriginalRecipeId() { return originalRecipeId; }
    public void setOriginalRecipeId(String originalRecipeId) { this.originalRecipeId = originalRecipeId; }

    public String getOriginalRecipeTitle() { return originalRecipeTitle; }
    public void setOriginalRecipeTitle(String originalRecipeTitle) { this.originalRecipeTitle = originalRecipeTitle; }

    public String getModificationExplanation() { return modificationExplanation; }
    public void setModificationExplanation(String modificationExplanation) { this.modificationExplanation = modificationExplanation; }

    public double getAverageRating() { return averageRating; }
    public void setAverageRating(double averageRating) { this.averageRating = averageRating; }

    public int getRatingCount() { return ratingCount; }
    public void setRatingCount(int ratingCount) { this.ratingCount = ratingCount; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }

    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }
}
