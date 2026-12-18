package com.example.recipeapp.core.config;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Konfiguracija za lakšu demonstraciju na odbrani projekta:
 * kada je uključen Demo režim, minuti tajmera i dani podsetnika se svode na sekunde.
 */
public final class DemoConfig {
    private static final String PREFS_NAME = "recipe_app_demo_prefs";
    private static final String KEY_DEMO_MODE = "demo_fast_time_enabled";

    private DemoConfig() {
    }

    public static boolean isFastTimeEnabled(Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_DEMO_MODE, true);
    }

    public static void setFastTimeEnabled(Context context, boolean enabled) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_DEMO_MODE, enabled).apply();
    }

    /**
     * U normalnom režimu vraća minutes * 60_000 ms.
     * U Demo režimu 1 minut = 1 sekunda (radi brze demonstracije tajmera).
     */
    public static long recipeMinutesToMillis(Context context, int minutes) {
        if (minutes <= 0) return 0L;
        return isFastTimeEnabled(context) ? minutes * 1000L : minutes * 60_000L;
    }

    /**
     * Prag upozorenja pred istek roka namirnice:
     * 7 dana u produkciji, ili 10 sekundi za demonstraciju notifikacije.
     */
    public static long expiryReminderDelayMillis(Context context, long expiryMillis) {
        if (isFastTimeEnabled(context)) {
            return 10_000L;
        }
        long sevenDaysMs = 7L * 24L * 60L * 60L * 1000L;
        long triggerAt = expiryMillis - sevenDaysMs;
        long delay = triggerAt - System.currentTimeMillis();
        return Math.max(delay, 5_000L);
    }
}
