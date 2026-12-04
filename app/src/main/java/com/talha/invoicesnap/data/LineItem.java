package com.talha.invoicesnap.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "line_items",
        foreignKeys = @ForeignKey(
                entity = Invoice.class,
                parentColumns = "id",
                childColumns = "invoiceId",
                onDelete = ForeignKey.CASCADE),
        indices = {@Index("invoiceId")})
public class LineItem {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String invoiceId = "";

    public String description;
    public double qty = 1;
    public double unitPrice;
    public double amount;
    /** Inventory product this line sells (sales invoices); null otherwise. */
    public String productId;
}
