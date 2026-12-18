package com.example.recipeapp.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "local_notifications")
public class LocalNotificationEntity {
    @PrimaryKey
    @NonNull
    public String id = "";

    @NonNull
    public String userId = "";

    @NonNull
    public String title = "";

    @NonNull
    public String message = "";

    @NonNull
    public String type = "SYSTEM";

    @Nullable
    public String referenceId;

    public boolean isRead;

    public long createdAt;
}
