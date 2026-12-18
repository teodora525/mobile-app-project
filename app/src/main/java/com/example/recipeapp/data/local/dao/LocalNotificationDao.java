package com.example.recipeapp.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.recipeapp.data.local.entity.LocalNotificationEntity;

import java.util.List;

@Dao
public interface LocalNotificationDao {

    @Query("SELECT * FROM local_notifications WHERE userId = :userId ORDER BY createdAt DESC")
    LiveData<List<LocalNotificationEntity>> observeForUser(String userId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(LocalNotificationEntity notification);

    @Query("UPDATE local_notifications SET isRead = :isRead WHERE id = :id")
    void setRead(String id, boolean isRead);
}
