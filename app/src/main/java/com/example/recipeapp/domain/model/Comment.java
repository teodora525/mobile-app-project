package com.example.recipeapp.domain.model;

import java.util.ArrayList;
import java.util.List;

public class Comment {
    private String id;
    private String recipeId;
    private String parentCommentId; // null za glavni komentar
    private String authorId;
    private String authorUsername;
    private String text;
    private List<String> imageUrls = new ArrayList<>();
    private long createdAt;
    private long updatedAt;
    private boolean deleted;

    public Comment() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getRecipeId() { return recipeId; }
    public void setRecipeId(String recipeId) { this.recipeId = recipeId; }

    public String getParentCommentId() { return parentCommentId; }
    public void setParentCommentId(String parentCommentId) { this.parentCommentId = parentCommentId; }

    public String getAuthorId() { return authorId; }
    public void setAuthorId(String authorId) { this.authorId = authorId; }

    public String getAuthorUsername() { return authorUsername; }
    public void setAuthorUsername(String authorUsername) { this.authorUsername = authorUsername; }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public List<String> getImageUrls() {
        if (imageUrls == null) imageUrls = new ArrayList<>();
        return imageUrls;
    }
    public void setImageUrls(List<String> imageUrls) { this.imageUrls = imageUrls; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }

    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }
}
