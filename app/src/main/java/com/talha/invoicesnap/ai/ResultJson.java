package com.talha.invoicesnap.ai;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Converts an {@link ExtractionResult} to/from JSON so it can travel between activities. */
public final class ResultJson {

    private ResultJson() {
    }

    public static String toJson(ExtractionResult r) {
        try {
            JSONObject o = new JSONObject();
            o.put("vendor", r.vendor == null ? JSONObject.NULL : r.vendor);
            o.put("invoiceNo", r.invoiceNo == null ? JSONObject.NULL : r.invoiceNo);
            o.put("currency", r.currency == null ? JSONObject.NULL : r.currency);
            o.put("dateMillis", r.dateMillis == null ? JSONObject.NULL : r.dateMillis);
            o.put("subtotal", r.subtotal == null ? JSONObject.NULL : r.subtotal);
            o.put("tax", r.tax == null ? JSONObject.NULL : r.tax);
            o.put("total", r.total == null ? JSONObject.NULL : r.total);
            o.put("source", r.source);
            o.put("warning", r.warning == null ? JSONObject.NULL : r.warning);
            o.put("confidence", r.confidence);
            o.put("rawText", r.rawText == null ? "" : r.rawText);
            JSONArray items = new JSONArray();
            for (ExtractionResult.Item i : r.items) {
                JSONObject io = new JSONObject();
                io.put("description", i.description);
                io.put("qty", i.qty);
                io.put("unitPrice", i.unitPrice);
                io.put("amount", i.amount);
                items.put(io);
            }
            o.put("items", items);
            return o.toString();
        } catch (JSONException e) {
            return "{}";
        }
    }

    public static ExtractionResult fromJson(String json) {
        ExtractionResult r = new ExtractionResult();
        try {
            JSONObject o = new JSONObject(json);
            r.vendor = str(o, "vendor");
            r.invoiceNo = str(o, "invoiceNo");
            r.currency = str(o, "currency");
            r.dateMillis = o.isNull("dateMillis") ? null : o.getLong("dateMillis");
            r.subtotal = dbl(o, "subtotal");
            r.tax = dbl(o, "tax");
            r.total = dbl(o, "total");
            r.source = o.optString("source", "MANUAL");
            r.warning = str(o, "warning");
            r.confidence = (float) o.optDouble("confidence", 0);
            r.rawText = o.optString("rawText", "");
            JSONArray items = o.optJSONArray("items");
            if (items != null) {
                for (int i = 0; i < items.length(); i++) {
                    JSONObject io = items.getJSONObject(i);
                    ExtractionResult.Item it = new ExtractionResult.Item();
                    it.description = io.optString("description", "");
                    it.qty = io.optDouble("qty", 1);
                    it.unitPrice = io.optDouble("unitPrice", 0);
                    it.amount = io.optDouble("amount", 0);
                    r.items.add(it);
                }
            }
        } catch (JSONException ignored) {
            // return whatever was parsed
        }
        return r;
    }

    private static String str(JSONObject o, String k) {
        return o.isNull(k) ? null : o.optString(k, null);
    }

    private static Double dbl(JSONObject o, String k) {
        return o.isNull(k) ? null : o.optDouble(k);
    }
}
