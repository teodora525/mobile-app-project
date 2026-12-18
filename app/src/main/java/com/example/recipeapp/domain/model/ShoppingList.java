package com.example.recipeapp.domain.model;

import java.util.ArrayList;
import java.util.List;

public class ShoppingList {
    private String id;
    private String userId;
    private String name;
    private long createdAt;
    private Long plannedDateTimeMillis;
    private boolean permanent;
    private boolean archived;
    private List<ShoppingListItem> items = new ArrayList<>();

    public ShoppingList() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public Long getPlannedDateTimeMillis() { return plannedDateTimeMillis; }
    public void setPlannedDateTimeMillis(Long plannedDateTimeMillis) { this.plannedDateTimeMillis = plannedDateTimeMillis; }

    public boolean isPermanent() { return permanent; }
    public void setPermanent(boolean permanent) { this.permanent = permanent; }

    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; }

    public List<ShoppingListItem> getItems() {
        if (items == null) items = new ArrayList<>();
        return items;
    }
    public void setItems(List<ShoppingListItem> items) { this.items = items; }
}
