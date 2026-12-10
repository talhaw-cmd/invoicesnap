package com.talha.invoicesnap.data;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * One row per field the AI extracted that the user then confirmed or corrected.
 * This table is the raw data for the "AI Accuracy" screen, which is what you
 * show your supervisor as measured results.
 */
@Entity(tableName = "corrections", indices = {@Index("userId")})
public class CorrectionLog {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public String userId;
    public String invoiceId;
    /** vendor, invoiceNo, date, subtotal, tax, total */
    public String field;
    public String aiValue;
    public String userValue;
    public boolean correct;
    /** GEMINI or OCR */
    public String source;
    public long createdAt;
}
