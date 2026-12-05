package com.talha.invoicesnap.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface InvoiceDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(Invoice invoice);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertIgnore(Invoice invoice);

    @Delete
    void delete(Invoice invoice);

    @Query("SELECT * FROM invoices WHERE id = :id")
    Invoice getById(String id);

    @Query("SELECT * FROM invoices WHERE id = :id")
    LiveData<Invoice> observeById(String id);

    @Query("SELECT * FROM invoices WHERE userId = :uid "
            + "AND (vendorName LIKE '%' || :q || '%' OR invoiceNo LIKE '%' || :q || '%') "
            + "AND (:categoryId IS NULL OR categoryId = :categoryId) "
            + "ORDER BY date DESC, createdAt DESC")
    LiveData<List<Invoice>> search(String uid, String q, String categoryId);

    @Query("SELECT * FROM invoices WHERE userId = :uid ORDER BY date DESC, createdAt DESC LIMIT 5")
    LiveData<List<Invoice>> observeRecent(String uid);

    @Query("SELECT * FROM invoices WHERE userId = :uid AND type = 'PURCHASE' AND date BETWEEN :from AND :to ORDER BY date DESC")
    List<Invoice> getBetween(String uid, long from, long to);

    @Query("SELECT COALESCE(SUM(total), 0) FROM invoices WHERE userId = :uid AND type = 'PURCHASE' AND date BETWEEN :from AND :to")
    LiveData<Double> observeTotal(String uid, long from, long to);

    @Query("SELECT COUNT(*) FROM invoices WHERE userId = :uid AND type = 'PURCHASE' AND date BETWEEN :from AND :to")
    LiveData<Integer> observeCount(String uid, long from, long to);

    @Query("SELECT categoryId AS categoryId, SUM(total) AS total FROM invoices "
            + "WHERE userId = :uid AND type = 'PURCHASE' AND date BETWEEN :from AND :to GROUP BY categoryId ORDER BY total DESC")
    LiveData<List<CategoryTotal>> observeCategoryTotals(String uid, long from, long to);

    @Query("SELECT vendorName AS name, COUNT(*) AS count, SUM(total) AS total FROM invoices "
            + "WHERE userId = :uid AND type = 'PURCHASE' GROUP BY LOWER(vendorName) ORDER BY total DESC")
    LiveData<List<VendorStat>> observeVendors(String uid);

    @Query("SELECT * FROM invoices WHERE userId = :uid AND LOWER(vendorName) = LOWER(:vendor) "
            + "AND ABS(total - :total) < 0.01 AND date BETWEEN :from AND :to AND id != :excludeId LIMIT 1")
    Invoice findDuplicate(String uid, String vendor, double total, long from, long to, String excludeId);

    @Query("SELECT categoryId FROM invoices WHERE userId = :uid AND LOWER(vendorName) = LOWER(:vendor) "
            + "AND categoryId IS NOT NULL ORDER BY createdAt DESC LIMIT 1")
    String lastCategoryForVendor(String uid, String vendor);

    @Query("SELECT * FROM invoices WHERE userId = :uid AND synced = 0")
    List<Invoice> getUnsynced(String uid);

    @Query("UPDATE invoices SET synced = 1 WHERE id = :id")
    void markSynced(String id);

    @Query("UPDATE invoices SET categoryId = :newId WHERE categoryId = :oldId")
    void reassignCategory(String oldId, String newId);

    // ---- blocking queries used by the assistant and the insights engine (call off the main thread)

    @Query("SELECT categoryId AS categoryId, SUM(total) AS total FROM invoices "
            + "WHERE userId = :uid AND type = 'PURCHASE' AND date BETWEEN :from AND :to GROUP BY categoryId ORDER BY total DESC")
    List<CategoryTotal> categoryTotalsSync(String uid, long from, long to);

    @Query("SELECT COALESCE(SUM(total), 0) FROM invoices WHERE userId = :uid AND type = 'PURCHASE' AND date BETWEEN :from AND :to")
    double sumSync(String uid, long from, long to);

    @Query("SELECT COUNT(*) FROM invoices WHERE userId = :uid AND type = 'PURCHASE' AND date BETWEEN :from AND :to")
    int countSync(String uid, long from, long to);

    @Query("SELECT vendorName AS name, COUNT(*) AS count, SUM(total) AS total FROM invoices "
            + "WHERE userId = :uid AND type = 'PURCHASE' AND date BETWEEN :from AND :to "
            + "GROUP BY LOWER(vendorName) ORDER BY total DESC LIMIT :limit")
    List<VendorStat> topVendorsSync(String uid, long from, long to, int limit);

    @Query("SELECT * FROM invoices WHERE userId = :uid AND ("
            + "vendorName LIKE '%' || :token || '%' OR invoiceNo LIKE '%' || :token || '%' "
            + "OR notes LIKE '%' || :token || '%' "
            + "OR id IN (SELECT invoiceId FROM line_items WHERE description LIKE '%' || :token || '%')) "
            + "ORDER BY date DESC LIMIT 20")
    List<Invoice> searchToken(String uid, String token);

    @Query("SELECT * FROM invoices WHERE userId = :uid AND categoryId = :cat ORDER BY date DESC LIMIT 10")
    List<Invoice> byCategory(String uid, String cat);

    @Query("SELECT * FROM invoices WHERE userId = :uid ORDER BY date DESC, createdAt DESC LIMIT :limit")
    List<Invoice> recentSync(String uid, int limit);

    @Query("SELECT * FROM line_items WHERE invoiceId = :invoiceId")
    List<LineItem> itemsFor(String invoiceId);

    @Query("SELECT li.description AS description, li.unitPrice AS unitPrice, i.date AS date, "
            + "i.vendorName AS vendor FROM line_items li JOIN invoices i ON i.id = li.invoiceId "
            + "WHERE i.userId = :uid AND i.type = 'PURCHASE' AND i.date >= :since AND li.unitPrice > 0 "
            + "AND li.description IS NOT NULL ORDER BY i.date ASC")
    List<ItemPrice> itemPricesSince(String uid, long since);

    // ---- business queries (sales, receivables, payables, filters)

    @Query("SELECT * FROM invoices WHERE userId = :uid "
            + "AND (vendorName LIKE '%' || :q || '%' OR invoiceNo LIKE '%' || :q || '%') "
            + "AND (:categoryId IS NULL OR categoryId = :categoryId) "
            + "AND (:type IS NULL OR type = :type) "
            + "AND (:unpaidOnly = 0 OR status != 'PAID') "
            + "ORDER BY date DESC, createdAt DESC")
    LiveData<List<Invoice>> searchFull(String uid, String q, String categoryId, String type, int unpaidOnly);

    @Query("SELECT COALESCE(SUM(total), 0) FROM invoices WHERE userId = :uid AND type = :type "
            + "AND date BETWEEN :from AND :to")
    double sumByType(String uid, String type, long from, long to);

    @Query("SELECT COUNT(*) FROM invoices WHERE userId = :uid AND type = :type AND date BETWEEN :from AND :to")
    int countByType(String uid, String type, long from, long to);

    @Query("SELECT COALESCE(SUM(tax), 0) FROM invoices WHERE userId = :uid AND type = :type "
            + "AND date BETWEEN :from AND :to")
    double taxByType(String uid, String type, long from, long to);

    /** Total still owed on unpaid and partly paid invoices of one type. */
    @Query("SELECT COALESCE(SUM(total - paidAmount), 0) FROM invoices "
            + "WHERE userId = :uid AND type = :type AND status != 'PAID'")
    double outstandingSync(String uid, String type);

    @Query("SELECT COALESCE(SUM(total - paidAmount), 0) FROM invoices "
            + "WHERE userId = :uid AND type = :type AND status != 'PAID'")
    LiveData<Double> observeOutstanding(String uid, String type);

    @Query("SELECT * FROM invoices WHERE userId = :uid AND status != 'PAID' AND dueDate > 0 "
            + "AND dueDate <= :until ORDER BY dueDate ASC")
    List<Invoice> dueBeforeSync(String uid, long until);

    @Query("SELECT * FROM invoices WHERE userId = :uid AND status != 'PAID' ORDER BY dueDate ASC LIMIT :limit")
    List<Invoice> unpaidSync(String uid, int limit);

    @Query("SELECT * FROM invoices WHERE userId = :uid AND type = :type AND date BETWEEN :from AND :to "
            + "ORDER BY date DESC")
    List<Invoice> betweenByType(String uid, String type, long from, long to);

    @Query("SELECT * FROM invoices WHERE partyId = :partyId ORDER BY date DESC, createdAt DESC")
    LiveData<List<Invoice>> observeForParty(String partyId);

    @Query("SELECT * FROM invoices WHERE userId = :uid AND partyId IS NULL AND type = 'PURCHASE' "
            + "AND vendorName IS NOT NULL AND vendorName != ''")
    List<Invoice> purchasesWithoutParty(String uid);

    @Query("UPDATE invoices SET partyId = :partyId WHERE id = :id")
    void setParty(String id, String partyId);

    @Query("SELECT * FROM line_items WHERE invoiceId IN "
            + "(SELECT id FROM invoices WHERE userId = :uid AND type = 'SALES' AND date BETWEEN :from AND :to)")
    List<LineItem> salesItemsSync(String uid, long from, long to);

    /** Updates payment state without replacing the row (a REPLACE would cascade-delete the line items). */
    @Query("UPDATE invoices SET status = :status, paidAmount = :paid, updatedAt = :now, synced = 0 WHERE id = :id")
    void updatePayment(String id, String status, double paid, long now);

    @Query("UPDATE invoices SET dueDate = :due, updatedAt = :now, synced = 0 WHERE id = :id")
    void updateDue(String id, long due, long now);

    @Query("SELECT * FROM invoices WHERE userId = :uid AND date >= :since ORDER BY date DESC")
    List<Invoice> sinceSync(String uid, long since);

    /** Category most often used for purchase lines with this exact description (case-insensitive). */
    @Query("SELECT i.categoryId FROM line_items li JOIN invoices i ON i.id = li.invoiceId "
            + "WHERE i.userId = :uid AND i.type = 'PURCHASE' AND i.categoryId IS NOT NULL "
            + "AND i.categoryId != 'cat_other' AND LOWER(li.description) = LOWER(:desc) "
            + "GROUP BY i.categoryId ORDER BY COUNT(*) DESC LIMIT 1")
    String categoryForItem(String uid, String desc);

    @Query("SELECT * FROM invoices WHERE partyId = :partyId LIMIT 1")
    List<Invoice> observeForPartySync(String partyId);
}
