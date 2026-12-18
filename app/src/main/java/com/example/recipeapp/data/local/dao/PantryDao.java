package com.example.recipeapp.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.recipeapp.data.local.entity.PantryItemEntity;

import java.util.List;

@Dao
public interface PantryDao {

    @Query("SELECT * FROM pantry_items WHERE userId = :userId AND syncStatus != 'PENDING_DELETE' ORDER BY ingredientName ASC")
    LiveData<List<PantryItemEntity>> observeActiveForUser(String userId);

    @Query("SELECT * FROM pantry_items WHERE userId = :userId AND syncStatus != 'PENDING_DELETE' ORDER BY ingredientName ASC")
    List<PantryItemEntity> getActiveForUserSync(String userId);

    @Query("SELECT * FROM pantry_items WHERE userId = :userId AND barcode = :barcode AND syncStatus != 'PENDING_DELETE' LIMIT 1")
    PantryItemEntity findByBarcodeSync(String userId, String barcode);

    @Query("SELECT * FROM pantry_items WHERE userId = :userId AND syncStatus != 'SYNCED'")
    List<PantryItemEntity> getPendingSyncItems(String userId);

    @Query("SELECT * FROM pantry_items WHERE id = :id LIMIT 1")
    PantryItemEntity findByIdSync(String id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(PantryItemEntity item);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertAll(List<PantryItemEntity> items);

    @Query("DELETE FROM pantry_items WHERE id = :id")
    void hardDelete(String id);
}
