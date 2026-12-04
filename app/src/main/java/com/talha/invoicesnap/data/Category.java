package com.talha.invoicesnap.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import java.util.UUID;

@Entity(tableName = "categories")
public class Category {

    public static final String OTHER_ID = "cat_other";

    @PrimaryKey
    @NonNull
    public String id = UUID.randomUUID().toString();

    public String name;
    /** ARGB colour. */
    public int color;
    public boolean isDefault;
}
