package com.talha.invoicesnap.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import java.util.UUID;

/** One stock change. {@code qty} is signed: positive in, negative out. */
@Entity(tableName = "stock_movements")
public class StockMovement {

    public static final String IN = "IN";
    public static final String OUT = "OUT";
    public static final String ADJUST = "ADJUST";

    @PrimaryKey
    @NonNull
    public String id = UUID.randomUUID().toString();

    public String userId;
    public String productId;
    public String type;
    public double qty;
    public double unitPrice;
    /** Set when the movement was created by an invoice. */
    public String invoiceId;
    public String note;
    public long date;
    public long createdAt;
    public boolean synced;
}
