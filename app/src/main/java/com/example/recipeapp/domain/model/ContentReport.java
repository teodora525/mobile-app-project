package com.example.recipeapp.domain.model;

public class ContentReport {
    public static final String TARGET_RECIPE = "RECIPE";
    public static final String TARGET_COMMENT = "COMMENT";
    public static final String TARGET_PHOTO = "PHOTO";

    public static final String STATUS_NEW = "NEW";
    public static final String STATUS_ACCEPTED = "ACCEPTED";
    public static final String STATUS_REJECTED = "REJECTED";

    private String id;
    private String targetType;
    private String targetId;
    private String recipeId;
    private String targetPreviewText;
    private String targetImageUrl;
    private String reporterId;
    private String reporterUsername;
    private String reason;
    private String status = STATUS_NEW;
    private String adminRejectionReason;
    private long createdAt;
    private long resolvedAt;
    private String resolvedByAdminId;

    public ContentReport() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }

    public String getTargetId() { return targetId; }
    public void setTargetId(String targetId) { this.targetId = targetId; }

    public String getRecipeId() { return recipeId; }
    public void setRecipeId(String recipeId) { this.recipeId = recipeId; }

    public String getTargetPreviewText() { return targetPreviewText; }
    public void setTargetPreviewText(String targetPreviewText) { this.targetPreviewText = targetPreviewText; }

    public String getTargetImageUrl() { return targetImageUrl; }
    public void setTargetImageUrl(String targetImageUrl) { this.targetImageUrl = targetImageUrl; }

    public String getReporterId() { return reporterId; }
    public void setReporterId(String reporterId) { this.reporterId = reporterId; }

    public String getReporterUsername() { return reporterUsername; }
    public void setReporterUsername(String reporterUsername) { this.reporterUsername = reporterUsername; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getAdminRejectionReason() { return adminRejectionReason; }
    public void setAdminRejectionReason(String adminRejectionReason) { this.adminRejectionReason = adminRejectionReason; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public long getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(long resolvedAt) { this.resolvedAt = resolvedAt; }

    public String getResolvedByAdminId() { return resolvedByAdminId; }
    public void setResolvedByAdminId(String resolvedByAdminId) { this.resolvedByAdminId = resolvedByAdminId; }
}
