package com.example.recipeapp.data.remote.api;

import com.google.gson.annotations.SerializedName;

public class OpenFoodFactsResponse {
    @SerializedName("status")
    public int status;

    @SerializedName("code")
    public String code;

    @SerializedName("product")
    public ProductDto product;

    public static class ProductDto {
        @SerializedName("product_name")
        public String productName;

        @SerializedName("product_name_sr")
        public String productNameSr;

        @SerializedName("generic_name")
        public String genericName;

        @SerializedName("brands")
        public String brands;

        @SerializedName("quantity")
        public String quantityRaw;

        @SerializedName("product_quantity")
        public String productQuantity;

        @SerializedName("product_quantity_unit")
        public String productQuantityUnit;
    }
}
