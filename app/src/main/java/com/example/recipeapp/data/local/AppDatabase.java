package com.example.recipeapp.data.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.example.recipeapp.data.local.dao.CachedIngredientDao;
import com.example.recipeapp.data.local.dao.LocalNotificationDao;
import com.example.recipeapp.data.local.dao.PantryDao;
import com.example.recipeapp.data.local.entity.CachedIngredientEntity;
import com.example.recipeapp.data.local.entity.LocalNotificationEntity;
import com.example.recipeapp.data.local.entity.PantryItemEntity;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Database(
        entities = {
                PantryItemEntity.class,
                CachedIngredientEntity.class,
                LocalNotificationEntity.class
        },
        version = 1,
        exportSchema = false
)
public abstract class AppDatabase extends RoomDatabase {
    private static volatile AppDatabase INSTANCE;

    public static final ExecutorService IO_EXECUTOR = Executors.newFixedThreadPool(4);

    public abstract PantryDao pantryDao();
    public abstract CachedIngredientDao cachedIngredientDao();
    public abstract LocalNotificationDao localNotificationDao();

    public static AppDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    AppDatabase.class,
                                    "recipe_app_local.db"
                            )
                            .fallbackToDestructiveMigration()
                            .build();
                }
            }
        }
        return INSTANCE;
    }
}
