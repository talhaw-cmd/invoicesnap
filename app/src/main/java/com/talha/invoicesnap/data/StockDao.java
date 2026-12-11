package com.talha.invoicesnap.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface StockDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(StockMovement m);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertIgnore(StockMovement m);

    /** Units that left stock (sales, outgoing adjustments) per product since a date. */
    @Query("SELECT productId AS productId, SUM(-qty) AS qty FROM stock_movements "
            + "WHERE userId = :uid AND qty < 0 AND date >= :since GROUP BY productId")
    List<ProductQty> outSince(String uid, long since);

    @Query("SELECT id FROM stock_movements WHERE invoiceId = :invoiceId")
    List<String> idsForInvoice(String invoiceId);

    @Query("DELETE FROM stock_movements WHERE invoiceId = :invoiceId")
    void deleteForInvoice(String invoiceId);

    @Query("SELECT id FROM stock_movements WHERE productId = :productId")
    List<String> idsForProduct(String productId);

    @Query("DELETE FROM stock_movements WHERE productId = :productId")
    void deleteForProduct(String productId);

    @Query("SELECT * FROM stock_movements WHERE productId = :productId ORDER BY date DESC, createdAt DESC")
    LiveData<List<StockMovement>> observeForProduct(String productId);

    @Query("SELECT * FROM stock_movements WHERE userId = :uid AND synced = 0")
    List<StockMovement> getUnsynced(String uid);

    @Query("UPDATE stock_movements SET synced = 1 WHERE id = :id")
    void markSynced(String id);
}
