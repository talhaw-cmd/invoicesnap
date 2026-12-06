package com.talha.invoicesnap.ai;

import java.util.ArrayList;
import java.util.List;

/** What the AI pipeline found on one invoice. Null means "not detected". */
public class ExtractionResult {

    public static class Item {
        public String description = "";
        public double qty = 1;
        public double unitPrice;
        public double amount;
    }

    public String vendor;
    public String invoiceNo;
    public String currency;
    public Long dateMillis;
    public Double subtotal;
    public Double tax;
    public Double total;
    public List<Item> items = new ArrayList<>();

    public String rawText = "";
    /** GEMINI, OCR or MANUAL */
    public String source = "MANUAL";
    /** Set when the preferred engine failed and we fell back (shown to the user). */
    public String warning;
    /** 0..1 */
    public float confidence;

    public boolean hasCoreData() {
        return total != null && total > 0;
    }

    /** Fills fields that are missing here from another result (e.g. OCR values behind Gemini). */
    public void mergeMissingFrom(ExtractionResult o) {
        if (o == null) {
            return;
        }
        if (isBlank(vendor)) vendor = o.vendor;
        if (isBlank(invoiceNo)) invoiceNo = o.invoiceNo;
        if (isBlank(currency)) currency = o.currency;
        if (dateMillis == null) dateMillis = o.dateMillis;
        if (subtotal == null) subtotal = o.subtotal;
        if (tax == null) tax = o.tax;
        if (total == null) total = o.total;
        if (items.isEmpty()) items = o.items;
        if (isBlank(rawText)) rawText = o.rawText;
    }

    /** Simple, explainable confidence: which key fields exist and whether the numbers add up. */
    public void computeConfidence() {
        float s = 0f;
        if (!isBlank(vendor)) s += 0.20f;
        if (dateMillis != null) s += 0.20f;
        if (total != null && total > 0) s += 0.35f;
        if (!isBlank(invoiceNo)) s += 0.10f;
        if (subtotal != null && tax != null && total != null
                && Math.abs(subtotal + tax - total) <= 1.0) {
            s += 0.15f;
        } else if (total != null && !items.isEmpty() && Math.abs(itemsSum() - total) <= 1.0) {
            s += 0.10f;
        }
        confidence = Math.min(1f, s);
    }

    public double itemsSum() {
        double sum = 0;
        for (Item i : items) {
            sum += i.amount;
        }
        return sum;
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
