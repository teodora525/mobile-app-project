package com.example.recipeapp.domain.model;

public class ShoppingListItem {
    private String itemId;
    private String ingredientId;
    private String ingredientName;
    private String ingredientType = Ingredient.TYPE_GENERIC;
    private String brand;
    private String barcode;
    private Double quantity;
    private String unit;
    private boolean purchased;

    public ShoppingListItem() {
    }

    public boolean isBranded() {
        return Ingredient.TYPE_BRANDED.equalsIgnoreCase(ingredientType);
    }

    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }

    public String getIngredientId() { return ingredientId; }
    public void setIngredientId(String ingredientId) { this.ingredientId = ingredientId; }

    public String getIngredientName() { return ingredientName; }
    public void setIngredientName(String ingredientName) { this.ingredientName = ingredientName; }

    public String getIngredientType() { return ingredientType; }
    public void setIngredientType(String ingredientType) { this.ingredientType = ingredientType; }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }

    public String getBarcode() { return barcode; }
    public void setBarcode(String barcode) { this.barcode = barcode; }

    public Double getQuantity() { return quantity; }
    public void setQuantity(Double quantity) { this.quantity = quantity; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public boolean isPurchased() { return purchased; }
    public void setPurchased(boolean purchased) { this.purchased = purchased; }
}
