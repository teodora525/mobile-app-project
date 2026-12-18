package com.example.recipeapp.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.recipeapp.data.local.entity.CachedIngredientEntity;

import java.util.List;

@Dao
public interface CachedIngredientDao {

    @Query("SELECT * FROM cached_ingredients ORDER BY name ASC")
    LiveData<List<CachedIngredientEntity>> observeAll();

    @Query("SELECT * FROM cached_ingredients ORDER BY name ASC")
    List<CachedIngredientEntity> getAllSync();

    @Query("SELECT COUNT(*) FROM cached_ingredients")
    int countSync();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertAll(List<CachedIngredientEntity> ingredients);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(CachedIngredientEntity ingredient);
}
