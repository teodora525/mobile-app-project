package com.example.recipeapp.domain.model;

import java.util.ArrayList;
import java.util.List;

public class Ingredient {
    public static final String TYPE_GENERIC = "GENERIC";
    public static final String TYPE_BRANDED = "BRANDED";

    private String id;
    private String name;
    private String nameLower;
    private String categoryId;
    private String categoryName;
    private String defaultUnit;
    private boolean allowOptionalQuantity;
    private String type = TYPE_GENERIC;
    private String brand;
    private String barcode;
    private List<String> allergenIds = new ArrayList<>();

    public Ingredient() {
    }

    public Ingredient(String id, String name, String categoryId, String categoryName,
                      String defaultUnit, boolean allowOptionalQuantity, String type,
                      String brand, String barcode, List<String> allergenIds) {
        this.id = id;
        this.name = name;
        this.nameLower = name != null ? name.toLowerCase() : "";
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.defaultUnit = defaultUnit;
        this.allowOptionalQuantity = allowOptionalQuantity;
        this.type = type != null ? type : TYPE_GENERIC;
        this.brand = brand;
        this.barcode = barcode;
        this.allergenIds = allergenIds != null ? allergenIds : new ArrayList<>();
    }

    public boolean isBranded() {
        return TYPE_BRANDED.equalsIgnoreCase(type);
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getNameLower() { return nameLower; }
    public void setNameLower(String nameLower) { this.nameLower = nameLower; }

    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public String getDefaultUnit() { return defaultUnit; }
    public void setDefaultUnit(String defaultUnit) { this.defaultUnit = defaultUnit; }

    public boolean isAllowOptionalQuantity() { return allowOptionalQuantity; }
    public void setAllowOptionalQuantity(boolean allowOptionalQuantity) { this.allowOptionalQuantity = allowOptionalQuantity; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }

    public String getBarcode() { return barcode; }
    public void setBarcode(String barcode) { this.barcode = barcode; }

    public List<String> getAllergenIds() {
        if (allergenIds == null) allergenIds = new ArrayList<>();
        return allergenIds;
    }
    public void setAllergenIds(List<String> allergenIds) { this.allergenIds = allergenIds; }
}
