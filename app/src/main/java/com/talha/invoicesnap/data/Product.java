package com.talha.invoicesnap.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import java.util.UUID;

/** An inventory product. Its stock is the sum of its stock movements. */
@Entity(tableName = "products")
public class Product {

    @PrimaryKey
    @NonNull
    public String id = UUID.randomUUID().toString();

    public String userId;
    public String name;
    public String sku;
    public String barcode;
    public String category;
    public String unit;
    public double reorderLevel;
    public double purchasePrice;
    public double sellingPrice;
    public long createdAt;
    public long updatedAt;
    public boolean synced;
}
