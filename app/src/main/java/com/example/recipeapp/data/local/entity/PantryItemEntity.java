package com.example.recipeapp.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "pantry_items")
public class PantryItemEntity {
    public static final String SYNC_SYNCED = "SYNCED";
    public static final String SYNC_PENDING_UPSERT = "PENDING_UPSERT";
    public static final String SYNC_PENDING_DELETE = "PENDING_DELETE";

    @PrimaryKey
    @NonNull
    public String id = "";

    @NonNull
    public String userId = "";

    @Nullable
    public String ingredientId;

    @NonNull
    public String ingredientName = "";

    @NonNull
    public String ingredientType = "GENERIC";

    @Nullable
    public String brand;

    @Nullable
    public String barcode;

    @Nullable
    public Double quantity;

    @Nullable
    public String unit;

    @Nullable
    public Long expiryDateMillis;

    public long lastModifiedAt;

    @NonNull
    public String syncStatus = SYNC_PENDING_UPSERT;
}
