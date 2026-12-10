package com.talha.invoicesnap.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import java.util.UUID;

/** A payment received (sales) or made (purchase) against one invoice. */
@Entity(tableName = "payments")
public class Payment {

    @PrimaryKey
    @NonNull
    public String id = UUID.randomUUID().toString();

    public String userId;
    public String invoiceId;
    public String partyId;
    public double amount;
    public long date;
    public String note;
    public long createdAt;
    public boolean synced;
}
