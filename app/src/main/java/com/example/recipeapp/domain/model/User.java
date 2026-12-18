package com.example.recipeapp.domain.model;

import java.util.ArrayList;
import java.util.List;

public class User {
    public static final String ROLE_USER = "USER";
    public static final String ROLE_ADMIN = "ADMIN";

    private String uid;
    private String username;
    private String usernameLower;
    private String email;
    private String role = ROLE_USER;
    private String profileImageUrl;
    private String region;
    private String bio;
    private int publishedRecipesCount;
    private List<String> favoriteRecipeIds = new ArrayList<>();
    private long createdAt;

    public User() {
    }

    public User(String uid, String username, String email, String role) {
        this.uid = uid;
        this.username = username;
        this.usernameLower = username != null ? username.toLowerCase() : "";
        this.email = email;
        this.role = role != null ? role : ROLE_USER;
        this.region = "Srbija";
        this.bio = "";
        this.publishedRecipesCount = 0;
        this.favoriteRecipeIds = new ArrayList<>();
        this.createdAt = System.currentTimeMillis();
    }

    public boolean isAdmin() {
        return ROLE_ADMIN.equalsIgnoreCase(role);
    }

    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getUsernameLower() { return usernameLower; }
    public void setUsernameLower(String usernameLower) { this.usernameLower = usernameLower; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getProfileImageUrl() { return profileImageUrl; }
    public void setProfileImageUrl(String profileImageUrl) { this.profileImageUrl = profileImageUrl; }

    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }

    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }

    public int getPublishedRecipesCount() { return publishedRecipesCount; }
    public void setPublishedRecipesCount(int publishedRecipesCount) { this.publishedRecipesCount = publishedRecipesCount; }

    public List<String> getFavoriteRecipeIds() {
        if (favoriteRecipeIds == null) favoriteRecipeIds = new ArrayList<>();
        return favoriteRecipeIds;
    }
    public void setFavoriteRecipeIds(List<String> favoriteRecipeIds) { this.favoriteRecipeIds = favoriteRecipeIds; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
}
