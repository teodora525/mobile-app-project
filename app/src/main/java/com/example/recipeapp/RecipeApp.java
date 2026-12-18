package com.example.recipeapp;

import android.app.Application;

import com.example.recipeapp.core.notification.NotificationHelper;
import com.example.recipeapp.core.util.FirebaseGuard;
import com.example.recipeapp.data.remote.firebase.SeedDataManager;

public class RecipeApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        FirebaseGuard.init(this);
        NotificationHelper.createChannels(this);
        SeedDataManager.ensureLocalAndRemoteSeed(this);
    }
}
