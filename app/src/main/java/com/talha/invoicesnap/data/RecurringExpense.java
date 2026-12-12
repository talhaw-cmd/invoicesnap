package com.talha.invoicesnap.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import java.util.UUID;

/** An expense that repeats every month (rent, internet...). A daily job creates the invoice. */
@Entity(tableName = "recurring_expenses")
public class RecurringExpense {

    @PrimaryKey
    @NonNull
    public String id = UUID.randomUUID().toString();

    public String userId;
    public String title;
    public double amount;
    public String categoryId;
    public int dayOfMonth = 1;
    public boolean active = true;
    /** "yyyy-MM" of the last month an invoice was created for. */
    public String lastRunTag;
    public long createdAt;
    public boolean synced;
}
