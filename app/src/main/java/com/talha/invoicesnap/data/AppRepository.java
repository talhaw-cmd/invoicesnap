package com.talha.invoicesnap.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.lifecycle.LiveData;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.talha.invoicesnap.ai.CategorySuggester;
import com.talha.invoicesnap.insights.Insight;
import com.talha.invoicesnap.insights.InsightsLoader;
import com.talha.invoicesnap.insights.InsightsWorker;
import com.talha.invoicesnap.util.SyncScheduler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Single source of truth for the UI. Room is the local source of truth (offline first);
 * Firestore is the cloud copy, kept in step by {@link #syncPendingBlocking()}.
 */
public class AppRepository {

    public interface Callback<T> {
        void onResult(T value);
    }

    private static volatile AppRepository instance;

    private final Context app;
    private final AppDatabase db;
    private final Executor io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private AppRepository(Context context) {
        this.app = context.getApplicationContext();
        this.db = AppDatabase.get(app);
    }

    public static AppRepository get(Context context) {
        if (instance == null) {
            synchronized (AppRepository.class) {
                if (instance == null) {
                    instance = new AppRepository(context);
                }
            }
        }
        return instance;
    }

    public String uid() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user == null ? "local" : user.getUid();
    }

    private <T> void post(Callback<T> cb, T value) {
        if (cb != null) {
            main.post(() -> cb.onResult(value));
        }
    }

    // ---------------------------------------------------------------- observers

    public LiveData<List<Invoice>> observeInvoices(String query, String categoryId) {
        return db.invoiceDao().search(uid(), query == null ? "" : query, categoryId);
    }

    /** {@code type} null = all types; {@code unpaidOnly} hides fully paid invoices. */
    public LiveData<List<Invoice>> observeInvoices(String query, String categoryId, String type, boolean unpaidOnly) {
        return db.invoiceDao().searchFull(uid(), query == null ? "" : query, categoryId, type, unpaidOnly ? 1 : 0);
    }

    public LiveData<List<Invoice>> observeRecent() {
        return db.invoiceDao().observeRecent(uid());
    }

    public LiveData<Invoice> observeInvoice(String id) {
        return db.invoiceDao().observeById(id);
    }

    public LiveData<List<LineItem>> observeItems(String invoiceId) {
        return db.lineItemDao().observeForInvoice(invoiceId);
    }

    public LiveData<List<Category>> observeCategories() {
        return db.categoryDao().observeAll();
    }

    public LiveData<Double> observeTotal(long from, long to) {
        return db.invoiceDao().observeTotal(uid(), from, to);
    }

    public LiveData<Integer> observeCount(long from, long to) {
        return db.invoiceDao().observeCount(uid(), from, to);
    }

    public LiveData<List<CategoryTotal>> observeCategoryTotals(long from, long to) {
        return db.invoiceDao().observeCategoryTotals(uid(), from, to);
    }

    public LiveData<List<VendorStat>> observeVendors() {
        return db.invoiceDao().observeVendors(uid());
    }

    public LiveData<List<FieldAccuracy>> observeAccuracy() {
        return db.correctionDao().observeAccuracy(uid());
    }

    // ---------------------------------------------------------------- one-shot reads

    public void getFull(String id, Callback<InvoiceWithItems> cb) {
        io.execute(() -> {
            Invoice inv = db.invoiceDao().getById(id);
            if (inv == null) {
                post(cb, null);
                return;
            }
            InvoiceWithItems out = new InvoiceWithItems();
            out.invoice = inv;
            out.items = db.lineItemDao().getForInvoice(id);
            post(cb, out);
        });
    }

    public void getInvoicesBetween(long from, long to, Callback<List<Invoice>> cb) {
        io.execute(() -> post(cb, db.invoiceDao().getBetween(uid(), from, to)));
    }

    public void getCategories(Callback<List<Category>> cb) {
        io.execute(() -> post(cb, db.categoryDao().getAll()));
    }

    /** Looks for an invoice from the same vendor with the same total within +/- 3 days. */
    public void findDuplicate(String vendor, double total, long date, String excludeId, Callback<Invoice> cb) {
        io.execute(() -> {
            long window = 3L * 24 * 60 * 60 * 1000;
            Invoice dup = db.invoiceDao().findDuplicate(
                    uid(), vendor == null ? "" : vendor, total, date - window, date + window,
                    excludeId == null ? "" : excludeId);
            post(cb, dup);
        });
    }

    /** Suggests a category from the vendor's history first, then from keywords. */
    public void suggestCategory(String vendor, String rawText, Callback<String> cb) {
        suggestCategory(vendor, rawText, null, cb);
    }

    /** Order: what you used for this vendor, what you used for the same items, keywords, then Gemini. */
    public void suggestCategory(String vendor, String rawText, List<String> itemDescs, Callback<String> cb) {
        io.execute(() -> post(cb, suggestCategoryBlocking(vendor, rawText, itemDescs, true)));
    }

    String suggestCategoryBlocking(String vendor, String rawText, List<String> itemDescs, boolean allowAi) {
        String id = null;
        if (vendor != null && !vendor.trim().isEmpty()) {
            id = db.invoiceDao().lastCategoryForVendor(uid(), vendor.trim());
        }
        if (id == null && itemDescs != null) {
            for (int i = 0; i < itemDescs.size() && i < 5 && id == null; i++) {
                String d = itemDescs.get(i);
                if (d != null && !d.trim().isEmpty()) {
                    id = db.invoiceDao().categoryForItem(uid(), d.trim());
                }
            }
        }
        if (id == null) {
            id = CategorySuggester.suggest(vendor, rawText);
        }
        if (allowAi && Category.OTHER_ID.equals(id)) {
            String ai = com.talha.invoicesnap.smart.SmartCategorizer.ask(app, vendor, itemDescs);
            if (ai != null) {
                id = ai;
            }
        }
        return id;
    }

    /**
     * Saves bills read from one photo as purchases (several receipts in one picture). Bills that match an
     * already saved one (same vendor, total and date) are skipped. Callback gets {saved, skipped}.
     */
    public void saveScannedBills(List<com.talha.invoicesnap.ai.ExtractionResult> bills, String imagePath,
                                 Callback<int[]> cb) {
        io.execute(() -> {
            int saved = 0;
            int skipped = 0;
            String cur = new com.talha.invoicesnap.util.PrefsManager(app).getCurrency();
            for (com.talha.invoicesnap.ai.ExtractionResult r : bills) {
                if (r.total == null || r.total <= 0) {
                    continue;
                }
                long date = r.dateMillis == null ? com.talha.invoicesnap.util.DateUtil.today() : r.dateMillis;
                String vendor = r.vendor == null ? "" : r.vendor;
                long day = 24L * 60 * 60 * 1000;
                if (!vendor.isEmpty() && db.invoiceDao().findDuplicate(uid(), vendor, r.total, date - day, date + day, "") != null) {
                    skipped++;
                    continue;
                }
                List<String> descs = new ArrayList<>();
                List<LineItem> items = new ArrayList<>();
                for (com.talha.invoicesnap.ai.ExtractionResult.Item it : r.items) {
                    LineItem li = new LineItem();
                    li.description = it.description;
                    li.qty = it.qty;
                    li.unitPrice = it.unitPrice;
                    li.amount = it.amount;
                    items.add(li);
                    descs.add(it.description);
                }
                Invoice inv = new Invoice();
                inv.vendorName = vendor;
                inv.invoiceNo = r.invoiceNo;
                inv.date = date;
                inv.subtotal = r.subtotal == null ? r.total : r.subtotal;
                inv.tax = r.tax == null ? 0 : r.tax;
                inv.total = r.total;
                inv.currency = r.currency == null || r.currency.isEmpty() ? cur : r.currency;
                inv.imagePath = imagePath;
                inv.confidence = r.confidence;
                inv.extractionSource = Invoice.SOURCE_GEMINI;
                inv.categoryId = suggestCategoryBlocking(vendor, r.rawText, descs, false);
                // Queued on this same single-thread executor, so the result below runs after all saves.
                saveInvoice(inv, items, null, null);
                saved++;
            }
            int s = saved;
            int k = skipped;
            io.execute(() -> post(cb, new int[]{s, k}));
        });
    }


    // ---------------------------------------------------------------- writes

    public void saveInvoice(Invoice inv, List<LineItem> items, List<CorrectionLog> logs, Callback<Boolean> cb) {
        io.execute(() -> {
            try {
                long now = System.currentTimeMillis();
                inv.userId = uid();
                inv.updatedAt = now;
                if (inv.createdAt == 0) {
                    inv.createdAt = now;
                }
                inv.synced = false;
                List<String> removedMovements = new ArrayList<>();
                db.runInTransaction(() -> {
                    if (inv.partyId == null) {
                        Party party = BizLogic.ensureParty(db, inv.userId, BizLogic.partyTypeFor(inv), inv.vendorName);
                        if (party != null) {
                            inv.partyId = party.id;
                        }
                    }
                    db.invoiceDao().insert(inv);
                    db.lineItemDao().deleteForInvoice(inv.id);
                    if (items != null && !items.isEmpty()) {
                        List<LineItem> copy = new ArrayList<>();
                        for (LineItem li : items) {
                            LineItem c = new LineItem();
                            c.invoiceId = inv.id;
                            c.description = li.description;
                            c.qty = li.qty;
                            c.unitPrice = li.unitPrice;
                            c.amount = li.amount;
                            c.productId = li.productId;
                            copy.add(c);
                        }
                        db.lineItemDao().insertAll(copy);
                    }
                    removedMovements.addAll(BizLogic.applyStock(db, inv, items));
                    if (logs != null && !logs.isEmpty()) {
                        for (CorrectionLog l : logs) {
                            l.invoiceId = inv.id;
                            l.userId = inv.userId;
                            l.createdAt = now;
                        }
                        db.correctionDao().insertAll(logs);
                    }
                });
                CloudSync.deleteBestEffort(inv.userId, CloudSync.MOVEMENTS, removedMovements);
                BizLogic.log(db, inv.userId, "INVOICE_SAVED", (Invoice.TYPE_SALES.equals(inv.type) ? "Sales " : "Purchase ")
                        + (inv.vendorName == null ? "" : inv.vendorName) + " " + inv.total);
                post(cb, true);
                SyncScheduler.syncNow(app);
                InsightsWorker.runNow(app);
            } catch (Exception e) {
                post(cb, false);
            }
        });
    }

    /** Deletes locally and in the cloud; returns the line items so the UI can offer Undo. */
    public void deleteInvoice(Invoice inv, Callback<List<LineItem>> cb) {
        io.execute(() -> {
            List<LineItem> items = db.lineItemDao().getForInvoice(inv.id);
            List<String> movementIds = db.stockDao().idsForInvoice(inv.id);
            List<String> paymentIds = db.paymentDao().idsForInvoice(inv.id);
            db.runInTransaction(() -> {
                db.stockDao().deleteForInvoice(inv.id);
                db.paymentDao().deleteForInvoice(inv.id);
                db.invoiceDao().delete(inv);
            });
            CloudSync.deleteBestEffort(inv.userId, CloudSync.MOVEMENTS, movementIds);
            CloudSync.deleteBestEffort(inv.userId, CloudSync.PAYMENTS, paymentIds);
            BizLogic.log(db, uid(), "INVOICE_DELETED", inv.vendorName == null ? "" : inv.vendorName);
            try {
                if (!"local".equals(inv.userId) && inv.userId != null) {
                    FirebaseFirestore.getInstance().collection("users").document(inv.userId)
                            .collection("invoices").document(inv.id).delete();
                }
            } catch (Exception ignored) {
                // Offline delete is queued by Firestore; a failure here must not block local delete.
            }
            post(cb, items);
        });
    }

    public void upsertCategory(Category c, Callback<Boolean> cb) {
        io.execute(() -> {
            db.categoryDao().insert(c);
            post(cb, true);
        });
    }

    public void deleteCategory(Category c, Callback<Boolean> cb) {
        io.execute(() -> {
            db.invoiceDao().reassignCategory(c.id, Category.OTHER_ID);
            db.categoryDao().delete(c);
            post(cb, true);
        });
    }

    // ---------------------------------------------------------------- sync

    private FirebaseFirestore firestore() {
        return FirebaseFirestore.getInstance();
    }

    /** Pushes every unsynced invoice to Firestore. Returns number pushed, or -1 on failure. */
    public int syncPendingBlocking() {
        String uid = uid();
        if ("local".equals(uid)) {
            return 0;
        }
        int pushed = 0;
        try {
            List<Invoice> pending = db.invoiceDao().getUnsynced(uid);
            for (Invoice inv : pending) {
                List<LineItem> items = db.lineItemDao().getForInvoice(inv.id);
                Tasks.await(firestore().collection("users").document(uid)
                        .collection("invoices").document(inv.id)
                        .set(toMap(inv, items)), 30, TimeUnit.SECONDS);
                db.invoiceDao().markSynced(inv.id);
                pushed++;
            }
            pushed += CloudSync.pushAll(db, uid);
            return pushed;
        } catch (Exception e) {
            return -1;
        }
    }

    public void syncNowAsync(Callback<Integer> cb) {
        io.execute(() -> post(cb, syncPendingBlocking()));
    }

    /** Downloads the user's invoices from Firestore into Room (existing rows are kept). */
    public void restoreFromCloud(Callback<Integer> cb) {
        io.execute(() -> post(cb, restoreBlocking()));
    }

    /** Blocking version: returns rows added, or -1 on failure / when not signed in. */
    public int restoreBlocking() {
        String uid = uid();
        if ("local".equals(uid)) {
            return -1;
        }
        try {
            QuerySnapshot snap = Tasks.await(firestore().collection("users").document(uid)
                    .collection("invoices").get(), 30, TimeUnit.SECONDS);
            int added = 0;
            for (DocumentSnapshot doc : snap.getDocuments()) {
                Invoice inv = fromDoc(doc, uid);
                if (inv == null) {
                    continue;
                }
                long rowId = db.invoiceDao().insertIgnore(inv);
                if (rowId != -1) {
                    added++;
                    List<LineItem> items = itemsFromDoc(doc, inv.id);
                    if (!items.isEmpty()) {
                        db.lineItemDao().insertAll(items);
                    }
                }
            }
            added += CloudSync.restoreAll(db, uid);
            return added;
        } catch (Exception e) {
            return -1;
        }
    }

    private static Map<String, Object> toMap(Invoice inv, List<LineItem> items) {
        Map<String, Object> m = new HashMap<>();
        m.put("vendorName", inv.vendorName);
        m.put("invoiceNo", inv.invoiceNo);
        m.put("date", inv.date);
        m.put("subtotal", inv.subtotal);
        m.put("tax", inv.tax);
        m.put("total", inv.total);
        m.put("currency", inv.currency);
        m.put("categoryId", inv.categoryId);
        m.put("notes", inv.notes);
        m.put("confidence", (double) inv.confidence);
        m.put("extractionSource", inv.extractionSource);
        m.put("type", inv.type);
        m.put("status", inv.status);
        m.put("paidAmount", inv.paidAmount);
        m.put("dueDate", inv.dueDate);
        m.put("partyId", inv.partyId);
        m.put("createdAt", inv.createdAt);
        m.put("updatedAt", inv.updatedAt);
        List<Map<String, Object>> list = new ArrayList<>();
        for (LineItem li : items) {
            Map<String, Object> im = new HashMap<>();
            im.put("description", li.description);
            im.put("qty", li.qty);
            im.put("unitPrice", li.unitPrice);
            im.put("amount", li.amount);
            im.put("productId", li.productId);
            list.add(im);
        }
        m.put("items", list);
        return m;
    }

    private static Invoice fromDoc(DocumentSnapshot d, String uid) {
        try {
            Invoice inv = new Invoice();
            inv.id = d.getId();
            inv.userId = uid;
            inv.vendorName = d.getString("vendorName");
            inv.invoiceNo = d.getString("invoiceNo");
            inv.date = num(d, "date").longValue();
            inv.subtotal = num(d, "subtotal");
            inv.tax = num(d, "tax");
            inv.total = num(d, "total");
            String cur = d.getString("currency");
            inv.currency = cur == null ? "PKR" : cur;
            inv.categoryId = d.getString("categoryId");
            inv.notes = d.getString("notes");
            inv.confidence = num(d, "confidence").floatValue();
            String src = d.getString("extractionSource");
            inv.extractionSource = src == null ? Invoice.SOURCE_MANUAL : src;
            String type = d.getString("type");
            inv.type = type == null ? Invoice.TYPE_PURCHASE : type;
            String status = d.getString("status");
            inv.status = status == null ? Invoice.STATUS_PAID : status;
            inv.paidAmount = num(d, "paidAmount");
            inv.dueDate = num(d, "dueDate").longValue();
            inv.partyId = d.getString("partyId");
            inv.createdAt = num(d, "createdAt").longValue();
            inv.updatedAt = num(d, "updatedAt").longValue();
            inv.synced = true;
            // The receipt photo is not stored in the cloud in this version.
            inv.imagePath = null;
            return inv;
        } catch (Exception e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static List<LineItem> itemsFromDoc(DocumentSnapshot d, String invoiceId) {
        List<LineItem> out = new ArrayList<>();
        Object raw = d.get("items");
        if (raw instanceof List) {
            for (Object o : (List<Object>) raw) {
                if (o instanceof Map) {
                    Map<String, Object> m = (Map<String, Object>) o;
                    LineItem li = new LineItem();
                    li.invoiceId = invoiceId;
                    li.description = m.get("description") == null ? "" : String.valueOf(m.get("description"));
                    li.qty = toDouble(m.get("qty"), 1);
                    li.unitPrice = toDouble(m.get("unitPrice"), 0);
                    li.amount = toDouble(m.get("amount"), 0);
                    li.productId = m.get("productId") == null ? null : String.valueOf(m.get("productId"));
                    out.add(li);
                }
            }
        }
        return out;
    }

    private static Double num(DocumentSnapshot d, String key) {
        Double v = d.getDouble(key);
        return v == null ? 0.0 : v;
    }

    private static double toDouble(Object o, double def) {
        return o instanceof Number ? ((Number) o).doubleValue() : def;
    }

    // ---------------------------------------------------------------- budgets and insights

    public LiveData<List<Budget>> observeBudgets() {
        return db.budgetDao().observeAll();
    }

    /** Sets the monthly limit of a category; a limit of 0 or less removes the budget. */
    public void setBudget(String categoryId, double limit, Callback<Boolean> cb) {
        io.execute(() -> {
            try {
                if (limit <= 0) {
                    db.budgetDao().remove(categoryId);
                } else {
                    Budget b = new Budget();
                    b.categoryId = categoryId;
                    b.monthlyLimit = limit;
                    db.budgetDao().upsert(b);
                }
                post(cb, true);
                InsightsWorker.runNow(app);
            } catch (Exception e) {
                post(cb, false);
            }
        });
    }

    public void loadInsights(Callback<List<Insight>> cb) {
        io.execute(() -> post(cb, InsightsLoader.load(app)));
    }
}
