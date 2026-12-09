package com.talha.invoicesnap.data;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Push and restore of the business tables (parties, payments, products, stock, recurring) to Firestore. */
final class CloudSync {

    static final String PARTIES = "parties";
    static final String PAYMENTS = "payments";
    static final String PRODUCTS = "products";
    static final String MOVEMENTS = "stock_movements";
    static final String RECURRING = "recurring";

    private CloudSync() {
    }

    private static void set(FirebaseFirestore fs, String uid, String coll, String id, Map<String, Object> m)
            throws Exception {
        Tasks.await(fs.collection("users").document(uid).collection(coll).document(id).set(m),
                30, TimeUnit.SECONDS);
    }

    static void deleteBestEffort(String uid, String coll, List<String> ids) {
        if (uid == null || "local".equals(uid) || ids == null) {
            return;
        }
        try {
            FirebaseFirestore fs = FirebaseFirestore.getInstance();
            for (String id : ids) {
                fs.collection("users").document(uid).collection(coll).document(id).delete();
            }
        } catch (Exception ignored) {
            // Offline deletes are queued by Firestore; a failure must not block the local change.
        }
    }

    /** Returns how many documents were pushed. Throws on the first failure. */
    static int pushAll(AppDatabase db, String uid) throws Exception {
        FirebaseFirestore fs = FirebaseFirestore.getInstance();
        int n = 0;
        for (Party p : db.partyDao().getUnsynced(uid)) {
            Map<String, Object> m = new HashMap<>();
            m.put("type", p.type);
            m.put("name", p.name);
            m.put("phone", p.phone);
            m.put("address", p.address);
            m.put("notes", p.notes);
            m.put("createdAt", p.createdAt);
            m.put("updatedAt", p.updatedAt);
            set(fs, uid, PARTIES, p.id, m);
            db.partyDao().markSynced(p.id);
            n++;
        }
        for (Product p : db.productDao().getUnsynced(uid)) {
            Map<String, Object> m = new HashMap<>();
            m.put("name", p.name);
            m.put("sku", p.sku);
            m.put("barcode", p.barcode);
            m.put("category", p.category);
            m.put("unit", p.unit);
            m.put("reorderLevel", p.reorderLevel);
            m.put("purchasePrice", p.purchasePrice);
            m.put("sellingPrice", p.sellingPrice);
            m.put("createdAt", p.createdAt);
            m.put("updatedAt", p.updatedAt);
            set(fs, uid, PRODUCTS, p.id, m);
            db.productDao().markSynced(p.id);
            n++;
        }
        for (StockMovement s : db.stockDao().getUnsynced(uid)) {
            Map<String, Object> m = new HashMap<>();
            m.put("productId", s.productId);
            m.put("type", s.type);
            m.put("qty", s.qty);
            m.put("unitPrice", s.unitPrice);
            m.put("invoiceId", s.invoiceId);
            m.put("note", s.note);
            m.put("date", s.date);
            m.put("createdAt", s.createdAt);
            set(fs, uid, MOVEMENTS, s.id, m);
            db.stockDao().markSynced(s.id);
            n++;
        }
        for (Payment p : db.paymentDao().getUnsynced(uid)) {
            Map<String, Object> m = new HashMap<>();
            m.put("invoiceId", p.invoiceId);
            m.put("partyId", p.partyId);
            m.put("amount", p.amount);
            m.put("date", p.date);
            m.put("note", p.note);
            m.put("createdAt", p.createdAt);
            set(fs, uid, PAYMENTS, p.id, m);
            db.paymentDao().markSynced(p.id);
            n++;
        }
        for (RecurringExpense r : db.recurringDao().getUnsynced(uid)) {
            Map<String, Object> m = new HashMap<>();
            m.put("title", r.title);
            m.put("amount", r.amount);
            m.put("categoryId", r.categoryId);
            m.put("dayOfMonth", r.dayOfMonth);
            m.put("active", r.active);
            m.put("lastRunTag", r.lastRunTag);
            m.put("createdAt", r.createdAt);
            set(fs, uid, RECURRING, r.id, m);
            db.recurringDao().markSynced(r.id);
            n++;
        }
        return n;
    }

    private static double d(DocumentSnapshot s, String k) {
        Double v = s.getDouble(k);
        return v == null ? 0 : v;
    }

    private static long l(DocumentSnapshot s, String k) {
        Long v = s.getLong(k);
        return v == null ? 0 : v;
    }

    /** Downloads the business tables; rows that already exist locally are kept. Returns rows added. */
    static int restoreAll(AppDatabase db, String uid) throws Exception {
        FirebaseFirestore fs = FirebaseFirestore.getInstance();
        int added = 0;
        for (DocumentSnapshot s : Tasks.await(fs.collection("users").document(uid).collection(PARTIES).get(),
                30, TimeUnit.SECONDS).getDocuments()) {
            Party p = new Party();
            p.id = s.getId();
            p.userId = uid;
            p.type = s.getString("type");
            p.name = s.getString("name");
            p.phone = s.getString("phone");
            p.address = s.getString("address");
            p.notes = s.getString("notes");
            p.createdAt = l(s, "createdAt");
            p.updatedAt = l(s, "updatedAt");
            p.synced = true;
            if (db.partyDao().insertIgnore(p) != -1) {
                added++;
            }
        }
        for (DocumentSnapshot s : Tasks.await(fs.collection("users").document(uid).collection(PRODUCTS).get(),
                30, TimeUnit.SECONDS).getDocuments()) {
            Product p = new Product();
            p.id = s.getId();
            p.userId = uid;
            p.name = s.getString("name");
            p.sku = s.getString("sku");
            p.barcode = s.getString("barcode");
            p.category = s.getString("category");
            p.unit = s.getString("unit");
            p.reorderLevel = d(s, "reorderLevel");
            p.purchasePrice = d(s, "purchasePrice");
            p.sellingPrice = d(s, "sellingPrice");
            p.createdAt = l(s, "createdAt");
            p.updatedAt = l(s, "updatedAt");
            p.synced = true;
            if (db.productDao().insertIgnore(p) != -1) {
                added++;
            }
        }
        for (DocumentSnapshot s : Tasks.await(fs.collection("users").document(uid).collection(MOVEMENTS).get(),
                30, TimeUnit.SECONDS).getDocuments()) {
            StockMovement m = new StockMovement();
            m.id = s.getId();
            m.userId = uid;
            m.productId = s.getString("productId");
            m.type = s.getString("type");
            m.qty = d(s, "qty");
            m.unitPrice = d(s, "unitPrice");
            m.invoiceId = s.getString("invoiceId");
            m.note = s.getString("note");
            m.date = l(s, "date");
            m.createdAt = l(s, "createdAt");
            m.synced = true;
            if (db.stockDao().insertIgnore(m) != -1) {
                added++;
            }
        }
        for (DocumentSnapshot s : Tasks.await(fs.collection("users").document(uid).collection(PAYMENTS).get(),
                30, TimeUnit.SECONDS).getDocuments()) {
            Payment p = new Payment();
            p.id = s.getId();
            p.userId = uid;
            p.invoiceId = s.getString("invoiceId");
            p.partyId = s.getString("partyId");
            p.amount = d(s, "amount");
            p.date = l(s, "date");
            p.note = s.getString("note");
            p.createdAt = l(s, "createdAt");
            p.synced = true;
            if (db.paymentDao().insertIgnore(p) != -1) {
                added++;
            }
        }
        for (DocumentSnapshot s : Tasks.await(fs.collection("users").document(uid).collection(RECURRING).get(),
                30, TimeUnit.SECONDS).getDocuments()) {
            RecurringExpense r = new RecurringExpense();
            r.id = s.getId();
            r.userId = uid;
            r.title = s.getString("title");
            r.amount = d(s, "amount");
            r.categoryId = s.getString("categoryId");
            r.dayOfMonth = (int) l(s, "dayOfMonth");
            Boolean act = s.getBoolean("active");
            r.active = act == null || act;
            r.lastRunTag = s.getString("lastRunTag");
            r.createdAt = l(s, "createdAt");
            r.synced = true;
            if (db.recurringDao().insertIgnore(r) != -1) {
                added++;
            }
        }
        return added;
    }
}
