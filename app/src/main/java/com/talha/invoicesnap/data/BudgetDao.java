package com.talha.invoicesnap.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface BudgetDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(Budget budget);

    @Query("DELETE FROM budgets WHERE categoryId = :categoryId")
    void remove(String categoryId);

    @Query("SELECT * FROM budgets")
    LiveData<List<Budget>> observeAll();

    @Query("SELECT * FROM budgets")
    List<Budget> getAll();
}
