package com.talha.invoicesnap.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import java.util.UUID;

/** A customer or a supplier. */
@Entity(tableName = "parties")
public class Party {

    public static final String CUSTOMER = "CUSTOMER";
    public static final String SUPPLIER = "SUPPLIER";

    @PrimaryKey
    @NonNull
    public String id = UUID.randomUUID().toString();

    public String userId;
    /** {@link #CUSTOMER} or {@link #SUPPLIER}. */
    public String type;
    public String name;
    public String phone;
    public String address;
    public String notes;
    public long createdAt;
    public long updatedAt;
    public boolean synced;
}
