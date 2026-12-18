package com.example.recipeapp.domain.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class PreparationStep {
    public static final String PREP_BOILING = "Kuvanje";
    public static final String PREP_BAKING = "Pečenje";
    public static final String PREP_FRYING = "Prženje";
    public static final String PREP_STEWING = "Dinstanje";
    public static final String PREP_GRILLING = "Grilovanje";
    public static final String PREP_BREADING = "Pohovanje";
    public static final String PREP_STEAMING = "Kuvanje na pari";
    public static final String PREP_NO_HEAT = "Priprema bez termičke obrade";
    public static final String PREP_OTHER = "Ostalo";

    public static final List<String> ALL_PREP_TYPES = Arrays.asList(
            PREP_BOILING,
            PREP_BAKING,
            PREP_FRYING,
            PREP_STEWING,
            PREP_GRILLING,
            PREP_BREADING,
            PREP_STEAMING,
            PREP_NO_HEAT,
            PREP_OTHER
    );

    private int order;
    private String title;
    private String description;
    private List<String> imageUrls = new ArrayList<>();
    private String prepType = PREP_NO_HEAT;
    private Integer durationMinutes; // obavezno za sve osim PREP_NO_HEAT i PREP_OTHER

    public PreparationStep() {
    }

    public PreparationStep(int order, String title, String description,
                           String prepType, Integer durationMinutes) {
        this.order = order;
        this.title = title;
        this.description = description;
        this.prepType = prepType;
        this.durationMinutes = durationMinutes;
        this.imageUrls = new ArrayList<>();
    }

    public static boolean isDurationMandatory(String prepType) {
        if (prepType == null) return false;
        return !PREP_NO_HEAT.equalsIgnoreCase(prepType) && !PREP_OTHER.equalsIgnoreCase(prepType);
    }

    public int getOrder() { return order; }
    public void setOrder(int order) { this.order = order; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public List<String> getImageUrls() {
        if (imageUrls == null) imageUrls = new ArrayList<>();
        return imageUrls;
    }
    public void setImageUrls(List<String> imageUrls) { this.imageUrls = imageUrls; }

    public String getPrepType() { return prepType; }
    public void setPrepType(String prepType) { this.prepType = prepType; }

    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
}
