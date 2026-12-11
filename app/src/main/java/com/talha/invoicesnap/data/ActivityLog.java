package com.talha.invoicesnap.data;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Local audit trail of important actions. Not synced. */
@Entity(tableName = "activity_log")
public class ActivityLog {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public String userId;
    public String action;
    public String description;
    public long createdAt;
}
