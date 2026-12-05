package com.talha.invoicesnap.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface LineItemDao {

    @Insert
    void insertAll(List<LineItem> items);

    @Query("DELETE FROM line_items WHERE invoiceId = :invoiceId")
    void deleteForInvoice(String invoiceId);

    @Query("SELECT * FROM line_items WHERE invoiceId = :invoiceId ORDER BY id")
    List<LineItem> getForInvoice(String invoiceId);

    @Query("SELECT * FROM line_items WHERE invoiceId = :invoiceId ORDER BY id")
    LiveData<List<LineItem>> observeForInvoice(String invoiceId);
}
