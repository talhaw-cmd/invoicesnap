package com.talha.invoicesnap.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface CorrectionDao {

    @Insert
    void insertAll(List<CorrectionLog> logs);

    @Query("SELECT field AS field, source AS source, COUNT(*) AS total, SUM(correct) AS correctCount "
            + "FROM corrections WHERE userId = :uid GROUP BY field, source ORDER BY source, field")
    LiveData<List<FieldAccuracy>> observeAccuracy(String uid);
}
