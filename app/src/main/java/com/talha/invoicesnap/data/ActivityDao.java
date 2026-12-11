package com.talha.invoicesnap.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface ActivityDao {

    @Insert
    void insert(ActivityLog log);

    @Query("SELECT * FROM activity_log WHERE userId = :uid ORDER BY createdAt DESC LIMIT 200")
    LiveData<List<ActivityLog>> observe(String uid);

    @Query("DELETE FROM activity_log WHERE createdAt < :before")
    void deleteOlderThan(long before);
}
