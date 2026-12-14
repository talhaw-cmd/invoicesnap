package com.talha.invoicesnap.ai;

import android.graphics.Bitmap;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerativeBackend;
import com.talha.invoicesnap.util.DateUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Sends the receipt photo to Gemini through Firebase AI Logic and asks for strict JSON.
 * The API key never lives in the app: Firebase AI Logic keeps it on Google's side.
 */
public class GeminiExtractor {

    /**
     * Model name. Google retires old model versions, so if you get a "model not found"
     * error, check the current name in the Firebase console / docs and change it here.
     */
//    public static final String MODEL_NAME = "gemini-1.5-flash";
    public static final String MODEL_NAME = "gemini-3.5-flash-lite";

    private static final String PROMPT =
            "You read invoices and receipts. They may be English, Urdu or Roman Urdu, printed or photographed. "
                    + "Return ONLY one JSON object, no markdown, with exactly these keys: "
                    + "vendor (string, the shop or company name), invoiceNo (string), "
                    + "date (string YYYY-MM-DD; dates in Pakistan are day/month/year), "
                    + "currency (ISO code such as PKR, USD), subtotal (number), tax (number), total (number), "
                    + "items (array of objects with description, qty, unitPrice, amount). "
                    + "Use null for anything you cannot read. Never guess or invent values. "
                    + "Numbers must be plain numbers without currency symbols or thousands separators.";

    private final GenerativeModelFutures model;

    public GeminiExtractor() {
        GenerativeModel gm = FirebaseAI.getInstance(GenerativeBackend.googleAI())
                .generativeModel(MODEL_NAME);
        model = GenerativeModelFutures.from(gm);
    }

    /** Blocking. Call from a background thread. */
    public ExtractionResult extract(Bitmap bitmap, String ocrText) throws Exception {
        String prompt = PROMPT;
        if (ocrText != null && !ocrText.trim().isEmpty()) {
            prompt += "\nOCR text of the same receipt, as a hint (it may contain mistakes):\n"
                    + (ocrText.length() > 3000 ? ocrText.substring(0, 3000) : ocrText);
        }
        Content content = new Content.Builder()
                .addImage(bitmap)
                .addText(prompt)
                .build();
        ListenableFuture<GenerateContentResponse> future = model.generateContent(content);
        GenerateContentResponse response = future.get(40, TimeUnit.SECONDS);
        String text = response.getText();
        if (text == null || text.trim().isEmpty()) {
            throw new IOException("Empty response from Gemini");
        }
        ExtractionResult r = parseJson(text);
        r.source = "GEMINI";
        return r;
    }

    private static final String MANY_PROMPT =
            "The photo may contain several separate receipts or invoices. Return ONLY one JSON object of the form "
                    + "{\"invoices\":[...]} with one array element per separate receipt, in reading order. "
                    + PROMPT.replace("Return ONLY one JSON object, no markdown, with exactly these keys:",
                    "Each array element is an object with exactly these keys:");

    /** Blocking. Reads every separate bill in one photo (up to 10). */
    public java.util.List<ExtractionResult> extractMany(Bitmap bitmap) throws Exception {
        Content content = new Content.Builder().addImage(bitmap).addText(MANY_PROMPT).build();
        ListenableFuture<GenerateContentResponse> future = model.generateContent(content);
        GenerateContentResponse response = future.get(60, TimeUnit.SECONDS);
        String text = response.getText();
        if (text == null || text.trim().isEmpty()) {
            throw new IOException("Empty response from Gemini");
        }
        return parseMany(text);
    }

    static java.util.List<ExtractionResult> parseMany(String text) throws Exception {
        String t = text.trim();
        int start = t.indexOf('{');
        int end = t.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IOException("No JSON object in response");
        }
        JSONObject o = new JSONObject(t.substring(start, end + 1));
        java.util.List<ExtractionResult> out = new java.util.ArrayList<>();
        JSONArray arr = o.optJSONArray("invoices");
        if (arr == null) {
            ExtractionResult single = parseObject(o);
            single.source = "GEMINI";
            single.computeConfidence();
            out.add(single);
        } else {
            for (int i = 0; i < arr.length() && i < 10; i++) {
                JSONObject io = arr.optJSONObject(i);
                if (io != null) {
                    ExtractionResult r = parseObject(io);
                    r.source = "GEMINI";
                    r.computeConfidence();
                    out.add(r);
                }
            }
        }
        return out;
    }

    /** Package-private for testing: parses Gemini's answer, tolerating ``` fences. */
    static ExtractionResult parseJson(String text) throws Exception {
        String t = text.trim();
        int start = t.indexOf('{');
        int end = t.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IOException("No JSON object in response");
        }
        return parseObject(new JSONObject(t.substring(start, end + 1)));
    }

    /** Package-private for testing: converts one invoice JSON object. */
    static ExtractionResult parseObject(JSONObject o) throws Exception {
        ExtractionResult r = new ExtractionResult();
        r.vendor = str(o, "vendor");
        r.invoiceNo = str(o, "invoiceNo");
        r.currency = str(o, "currency");
        r.subtotal = dbl(o, "subtotal");
        r.tax = dbl(o, "tax");
        r.total = dbl(o, "total");

        String date = str(o, "date");
        if (date != null && date.matches("\\d{4}-\\d{1,2}-\\d{1,2}")) {
            String[] p = date.split("-");
            int y = Integer.parseInt(p[0]);
            int m = Integer.parseInt(p[1]);
            int d = Integer.parseInt(p[2]);
            if (y >= 2000 && y <= 2100 && m >= 1 && m <= 12 && d >= 1 && d <= 31) {
                r.dateMillis = DateUtil.noon(y, m, d);
            }
        }

        JSONArray items = o.optJSONArray("items");
        if (items != null) {
            for (int i = 0; i < items.length() && i < 50; i++) {
                JSONObject io = items.optJSONObject(i);
                if (io == null) {
                    continue;
                }
                ExtractionResult.Item it = new ExtractionResult.Item();
                String desc = str(io, "description");
                it.description = desc == null ? "" : desc;
                Double q = dbl(io, "qty");
                Double u = dbl(io, "unitPrice");
                Double a = dbl(io, "amount");
                it.qty = q == null ? 1 : q;
                it.unitPrice = u == null ? 0 : u;
                it.amount = a == null ? it.qty * it.unitPrice : a;
                if (!it.description.isEmpty() || it.amount > 0) {
                    r.items.add(it);
                }
            }
        }
        return r;
    }

    private static String str(JSONObject o, String key) {
        if (o.isNull(key) || !o.has(key)) {
            return null;
        }
        String s = o.optString(key, null);
        if (s == null || s.trim().isEmpty() || s.equalsIgnoreCase("null")) {
            return null;
        }
        return s.trim();
    }

    private static Double dbl(JSONObject o, String key) {
        if (o.isNull(key) || !o.has(key)) {
            return null;
        }
        Object v = o.opt(key);
        if (v instanceof Number) {
            return ((Number) v).doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(v).replaceAll("[^0-9.\\-]", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
