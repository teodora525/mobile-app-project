package com.example.recipeapp.domain.model;

import java.util.ArrayList;
import java.util.List;

public class RecipeIngredient {
    private String ingredientId;
    private String name;
    private String type = Ingredient.TYPE_GENERIC;
    private String brand;
    private Double quantity; // nullable za "so po ukusu"
    private String unit;
    private String quantityNote; // npr. "po ukusu"
    private List<String> allergenIds = new ArrayList<>();

    public RecipeIngredient() {
    }

    public RecipeIngredient(String ingredientId, String name, String type, String brand,
                            Double quantity, String unit, String quantityNote, List<String> allergenIds) {
        this.ingredientId = ingredientId;
        this.name = name;
        this.type = type != null ? type : Ingredient.TYPE_GENERIC;
        this.brand = brand;
        this.quantity = quantity;
        this.unit = unit;
        this.quantityNote = quantityNote;
        this.allergenIds = allergenIds != null ? allergenIds : new ArrayList<>();
    }

    public boolean isBranded() {
        return Ingredient.TYPE_BRANDED.equalsIgnoreCase(type);
    }

    public String getIngredientId() { return ingredientId; }
    public void setIngredientId(String ingredientId) { this.ingredientId = ingredientId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }

    public Double getQuantity() { return quantity; }
    public void setQuantity(Double quantity) { this.quantity = quantity; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public String getQuantityNote() { return quantityNote; }
    public void setQuantityNote(String quantityNote) { this.quantityNote = quantityNote; }

    public List<String> getAllergenIds() {
        if (allergenIds == null) allergenIds = new ArrayList<>();
        return allergenIds;
    }
    public void setAllergenIds(List<String> allergenIds) { this.allergenIds = allergenIds; }
}
