package com.talha.invoicesnap.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface PartyDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(Party party);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertIgnore(Party party);

    @Query("DELETE FROM parties WHERE id = :id")
    void delete(String id);

    @Query("SELECT * FROM parties WHERE id = :id")
    Party getById(String id);

    @Query("SELECT * FROM parties WHERE id = :id")
    LiveData<Party> observeById(String id);

    @Query("SELECT * FROM parties WHERE userId = :uid AND type = :type AND LOWER(name) = LOWER(:name) LIMIT 1")
    Party findByName(String uid, String type, String name);

    @Query("SELECT * FROM parties WHERE userId = :uid AND type = :type ORDER BY name")
    List<Party> getAll(String uid, String type);

    @Query("SELECT * FROM parties WHERE userId = :uid AND synced = 0")
    List<Party> getUnsynced(String uid);

    @Query("UPDATE parties SET synced = 1 WHERE id = :id")
    void markSynced(String id);

    @Query("SELECT p.id AS id, p.name AS name, p.type AS type, p.phone AS phone, "
            + "COUNT(i.id) AS invoiceCount, COALESCE(SUM(i.total), 0) AS total, "
            + "COALESCE(SUM(CASE WHEN i.status = 'PAID' THEN 0 ELSE i.total - i.paidAmount END), 0) AS outstanding "
            + "FROM parties p LEFT JOIN invoices i ON i.partyId = p.id "
            + "WHERE p.userId = :uid AND p.type = :type GROUP BY p.id ORDER BY outstanding DESC, p.name")
    LiveData<List<PartyStat>> observeStats(String uid, String type);

    @Query("SELECT p.id AS id, p.name AS name, p.type AS type, p.phone AS phone, "
            + "COUNT(i.id) AS invoiceCount, COALESCE(SUM(i.total), 0) AS total, "
            + "COALESCE(SUM(CASE WHEN i.status = 'PAID' THEN 0 ELSE i.total - i.paidAmount END), 0) AS outstanding "
            + "FROM parties p LEFT JOIN invoices i ON i.partyId = p.id "
            + "WHERE p.userId = :uid AND p.type = :type GROUP BY p.id ORDER BY total DESC LIMIT :limit")
    List<PartyStat> topSync(String uid, String type, int limit);

    @Query("SELECT p.id AS id, p.name AS name, p.type AS type, p.phone AS phone, "
            + "COUNT(i.id) AS invoiceCount, COALESCE(SUM(i.total), 0) AS total, "
            + "COALESCE(SUM(CASE WHEN i.status = 'PAID' THEN 0 ELSE i.total - i.paidAmount END), 0) AS outstanding "
            + "FROM parties p LEFT JOIN invoices i ON i.partyId = p.id "
            + "WHERE p.userId = :uid AND p.type = :type GROUP BY p.id ORDER BY outstanding DESC")
    List<PartyStat> statsSync(String uid, String type);
}
