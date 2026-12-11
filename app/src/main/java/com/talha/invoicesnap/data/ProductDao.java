package com.talha.invoicesnap.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface ProductDao {

    String STOCK = "COALESCE((SELECT SUM(m.qty) FROM stock_movements m WHERE m.productId = products.id), 0)";

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(Product product);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertIgnore(Product product);

    @Query("DELETE FROM products WHERE id = :id")
    void delete(String id);

    @Query("SELECT * FROM products WHERE id = :id")
    Product getById(String id);

    @Query("SELECT * FROM products WHERE userId = :uid AND LOWER(name) = LOWER(:name) LIMIT 1")
    Product findByName(String uid, String name);

    @Query("SELECT * FROM products WHERE userId = :uid AND barcode = :barcode AND barcode != '' LIMIT 1")
    Product findByBarcode(String uid, String barcode);

    @Query("SELECT *, " + STOCK + " AS stock FROM products WHERE userId = :uid "
            + "AND (name LIKE '%' || :q || '%' OR sku LIKE '%' || :q || '%' OR barcode LIKE '%' || :q || '%' "
            + "OR category LIKE '%' || :q || '%') ORDER BY name")
    LiveData<List<ProductStock>> observe(String uid, String q);

    @Query("SELECT *, " + STOCK + " AS stock FROM products WHERE userId = :uid ORDER BY name")
    List<ProductStock> allSync(String uid);

    @Query("SELECT *, " + STOCK + " AS stock FROM products WHERE id = :id")
    ProductStock stockOf(String id);

    @Query("SELECT * FROM products WHERE userId = :uid AND synced = 0")
    List<Product> getUnsynced(String uid);

    @Query("UPDATE products SET synced = 1 WHERE id = :id")
    void markSynced(String id);

    /** Categories already used by this user's products, for the category dropdown. */
    @Query("SELECT DISTINCT category FROM products WHERE userId = :uid AND category IS NOT NULL AND category != '' ORDER BY category")
    List<String> categoriesSync(String uid);
}
