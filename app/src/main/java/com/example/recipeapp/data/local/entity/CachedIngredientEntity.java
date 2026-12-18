package com.example.recipeapp.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "cached_ingredients")
public class CachedIngredientEntity {
    @PrimaryKey
    @NonNull
    public String id = "";

    @NonNull
    public String name = "";

    @NonNull
    public String nameLower = "";

    @NonNull
    public String categoryId = "";

    @NonNull
    public String categoryName = "";

    @NonNull
    public String defaultUnit = "g";

    public boolean allowOptionalQuantity;

    @NonNull
    public String type = "GENERIC";

    @Nullable
    public String brand;

    @Nullable
    public String barcode;

    /**
     * CSV lista ID-eva alergena (npr. "allergen_milk,allergen_gluten").
     */
    @NonNull
    public String allergenIdsCsv = "";
}
