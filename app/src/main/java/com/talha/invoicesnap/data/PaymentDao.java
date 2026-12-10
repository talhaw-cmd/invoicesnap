package com.talha.invoicesnap.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface PaymentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(Payment payment);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertIgnore(Payment payment);

    @Query("SELECT * FROM payments WHERE userId = :uid")
    List<Payment> allSync(String uid);

    @Query("SELECT id FROM payments WHERE invoiceId = :invoiceId")
    List<String> idsForInvoice(String invoiceId);

    @Query("DELETE FROM payments WHERE invoiceId = :invoiceId")
    void deleteForInvoice(String invoiceId);

    @Query("SELECT * FROM payments WHERE invoiceId = :invoiceId ORDER BY date DESC, createdAt DESC")
    LiveData<List<Payment>> observeForInvoice(String invoiceId);

    @Query("SELECT * FROM payments WHERE partyId = :partyId ORDER BY date DESC, createdAt DESC")
    LiveData<List<Payment>> observeForParty(String partyId);

    @Query("SELECT * FROM payments WHERE userId = :uid AND synced = 0")
    List<Payment> getUnsynced(String uid);

    @Query("UPDATE payments SET synced = 1 WHERE id = :id")
    void markSynced(String id);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM payments p JOIN invoices i ON i.id = p.invoiceId "
            + "WHERE p.userId = :uid AND i.type = :type AND p.date BETWEEN :from AND :to")
    double sumByTypeSync(String uid, String type, long from, long to);
}
