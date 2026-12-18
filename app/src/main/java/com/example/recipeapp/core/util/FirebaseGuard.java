package com.example.recipeapp.core.util;

import android.content.Context;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;

/**
 * Sigurna provera da li je Firebase konfigurisan (app/google-services.json prisutan).
 * Sprečava pad aplikacije pre nego što se poveže Firebase projekat.
 */
public final class FirebaseGuard {
    private static boolean configured = false;

    private FirebaseGuard() {
    }

    public static void init(Context context) {
        try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp app = FirebaseApp.initializeApp(context);
                configured = (app != null);
            } else {
                configured = true;
            }
            if (configured) {
                FirebaseFirestore db = FirebaseFirestore.getInstance();
                FirebaseFirestoreSettings settings = new FirebaseFirestoreSettings.Builder()
                        .setPersistenceEnabled(true)
                        .build();
                db.setFirestoreSettings(settings);
            }
        } catch (Exception e) {
            configured = false;
        }
    }

    public static boolean isConfigured() {
        return configured;
    }

    public static FirebaseAuth getAuth() {
        return configured ? FirebaseAuth.getInstance() : null;
    }

    public static FirebaseFirestore getFirestore() {
        return configured ? FirebaseFirestore.getInstance() : null;
    }
}
