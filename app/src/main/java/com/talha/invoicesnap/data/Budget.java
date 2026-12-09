package com.talha.invoicesnap.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Monthly spending limit for one category. Stored on the phone only. */
@Entity(tableName = "budgets")
public class Budget {

    @PrimaryKey
    @NonNull
    public String categoryId = "";

    public double monthlyLimit;
}
