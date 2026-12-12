package com.talha.invoicesnap.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface RecurringDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(RecurringExpense r);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertIgnore(RecurringExpense r);

    @Query("DELETE FROM recurring_expenses WHERE id = :id")
    void delete(String id);

    @Query("SELECT * FROM recurring_expenses WHERE userId = :uid ORDER BY title")
    LiveData<List<RecurringExpense>> observe(String uid);

    @Query("SELECT * FROM recurring_expenses WHERE userId = :uid AND active = 1")
    List<RecurringExpense> activeSync(String uid);

    @Query("SELECT * FROM recurring_expenses WHERE userId = :uid AND synced = 0")
    List<RecurringExpense> getUnsynced(String uid);

    @Query("UPDATE recurring_expenses SET synced = 1 WHERE id = :id")
    void markSynced(String id);

    @Query("UPDATE recurring_expenses SET lastRunTag = :tag, synced = 0 WHERE id = :id")
    void setLastRun(String id, String tag);
}
