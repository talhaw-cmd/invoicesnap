package com.talha.invoicesnap.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import java.util.UUID;

/** One scanned or manually entered invoice/receipt. */
@Entity(tableName = "invoices", indices = {@Index("userId"), @Index("categoryId"), @Index("vendorName")})
public class Invoice {

    public static final String SOURCE_GEMINI = "GEMINI";
    public static final String SOURCE_OCR = "OCR";
    public static final String SOURCE_MANUAL = "MANUAL";

    public static final String TYPE_PURCHASE = "PURCHASE";
    public static final String TYPE_SALES = "SALES";

    public static final String STATUS_PAID = "PAID";
    public static final String STATUS_UNPAID = "UNPAID";
    public static final String STATUS_PARTIAL = "PARTIAL";

    @PrimaryKey
    @NonNull
    public String id = UUID.randomUUID().toString();

    public String userId;
    public String vendorName;
    public String invoiceNo;
    /** Invoice date, stored as epoch millis (noon local time). */
    public long date;
    public double subtotal;
    public double tax;
    public double total;
    public String currency = "PKR";
    public String categoryId;
    /** Absolute path of the receipt photo inside app storage. */
    public String imagePath;
    public String notes;
    public float confidence;
    public String extractionSource = SOURCE_MANUAL;
    /** False until the invoice has been pushed to Firestore. */
    public boolean synced;
    public long createdAt;
    public long updatedAt;

    /** PURCHASE (money out, includes scanned receipts and expenses) or SALES (money in). */
    @NonNull
    @ColumnInfo(defaultValue = "'PURCHASE'")
    public String type = TYPE_PURCHASE;
    /** PAID, UNPAID or PARTIAL. */
    @NonNull
    @ColumnInfo(defaultValue = "'PAID'")
    public String status = STATUS_PAID;
    /** Amount paid so far; only meaningful while the status is not PAID. */
    @ColumnInfo(defaultValue = "0")
    public double paidAmount;
    /** Due date in epoch millis, 0 when there is none. */
    @ColumnInfo(defaultValue = "0")
    public long dueDate;
    /** Customer (sales) or supplier (purchase) id. */
    public String partyId;

    /** Money still owed on this invoice. */
    public double outstanding() {
        return STATUS_PAID.equals(status) ? 0 : Math.max(0, total - paidAmount);
    }
}
