package com.talha.invoicesnap.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.lifecycle.LiveData;

import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.SyncScheduler;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/** Parties, payments, products, stock, recurring expenses and activity log for the UI. */
public class BizRepository {

    public interface Callback<T> {
        void onResult(T value);
    }

    private static volatile BizRepository instance;

    private final Context app;
    private final AppDatabase db;
    private final AppRepository base;
    private final Executor io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private BizRepository(Context context) {
        app = context.getApplicationContext();
        db = AppDatabase.get(app);
        base = AppRepository.get(app);
    }

    public static BizRepository get(Context context) {
        if (instance == null) {
            synchronized (BizRepository.class) {
                if (instance == null) {
                    instance = new BizRepository(context);
                }
            }
        }
        return instance;
    }

    private String uid() {
        return base.uid();
    }

    private <T> void post(Callback<T> cb, T value) {
        if (cb != null) {
            main.post(() -> cb.onResult(value));
        }
    }

    // ---------------------------------------------------------------- parties

    public LiveData<List<PartyStat>> observeParties(String type) {
        return db.partyDao().observeStats(uid(), type);
    }

    public LiveData<Party> observeParty(String id) {
        return db.partyDao().observeById(id);
    }

    public LiveData<List<Invoice>> observePartyInvoices(String partyId) {
        return db.invoiceDao().observeForParty(partyId);
    }

    public LiveData<List<Payment>> observePartyPayments(String partyId) {
        return db.paymentDao().observeForParty(partyId);
    }

    public LiveData<List<Payment>> observeInvoicePayments(String invoiceId) {
        return db.paymentDao().observeForInvoice(invoiceId);
    }

    public LiveData<Double> observeOutstanding(String invoiceType) {
        return db.invoiceDao().observeOutstanding(uid(), invoiceType);
    }

    public void getParties(String type, Callback<List<Party>> cb) {
        io.execute(() -> post(cb, db.partyDao().getAll(uid(), type)));
    }

    public void saveParty(Party p, Callback<Boolean> cb) {
        io.execute(() -> {
            long now = System.currentTimeMillis();
            p.userId = uid();
            p.updatedAt = now;
            if (p.createdAt == 0) {
                p.createdAt = now;
            }
            p.synced = false;
            db.partyDao().insert(p);
            BizLogic.log(db, p.userId, "PARTY_SAVED", p.type + " " + p.name);
            post(cb, true);
            SyncScheduler.syncNow(app);
        });
    }

    /** Deleting is refused (false) while the party still has invoices. */
    public void deleteParty(String id, Callback<Boolean> cb) {
        io.execute(() -> {
            List<Invoice> any = db.invoiceDao().observeForPartySync(id);
            if (!any.isEmpty()) {
                post(cb, false);
                return;
            }
            db.partyDao().delete(id);
            CloudSync.deleteBestEffort(uid(), CloudSync.PARTIES, java.util.Collections.singletonList(id));
            post(cb, true);
        });
    }

    // ---------------------------------------------------------------- payments and due dates

    /** Records a payment (capped at the outstanding amount). Returns false if nothing is owed. */
    public void recordPayment(String invoiceId, double amount, String note, Callback<Boolean> cb) {
        io.execute(() -> {
            Invoice inv = db.invoiceDao().getById(invoiceId);
            if (inv == null || amount <= 0) {
                post(cb, false);
                return;
            }
            double pay = Math.min(amount, inv.outstanding());
            if (pay <= 0) {
                post(cb, false);
                return;
            }
            long now = System.currentTimeMillis();
            double paid = inv.paidAmount + pay;
            boolean full = paid >= inv.total - 0.005;
            db.runInTransaction(() -> {
                Payment p = new Payment();
                p.userId = uid();
                p.invoiceId = inv.id;
                p.partyId = inv.partyId;
                p.amount = pay;
                p.date = DateUtil.today();
                p.note = note;
                p.createdAt = now;
                db.paymentDao().insert(p);
                db.invoiceDao().updatePayment(inv.id, full ? Invoice.STATUS_PAID : Invoice.STATUS_PARTIAL,
                        full ? inv.total : paid, now);
            });
            BizLogic.log(db, uid(), "PAYMENT", (inv.vendorName == null ? "" : inv.vendorName) + " " + pay);
            post(cb, true);
            SyncScheduler.syncNow(app);
        });
    }


    /** Marks an invoice as not paid yet (clears the paid amount). */
    public void markUnpaid(String invoiceId, Callback<Boolean> cb) {
        io.execute(() -> {
            db.invoiceDao().updatePayment(invoiceId, Invoice.STATUS_UNPAID, 0, System.currentTimeMillis());
            post(cb, true);
            SyncScheduler.syncNow(app);
        });
    }

    /** Pass 0 to clear the due date. */
    public void setDueDate(String invoiceId, long dueDate, Callback<Boolean> cb) {
        io.execute(() -> {
            db.invoiceDao().updateDue(invoiceId, dueDate, System.currentTimeMillis());
            post(cb, true);
            SyncScheduler.syncNow(app);
        });
    }

    // ---------------------------------------------------------------- products and stock

    public LiveData<List<ProductStock>> observeProducts(String query) {
        return db.productDao().observe(uid(), query == null ? "" : query);
    }

    public void getProductCategories(Callback<List<String>> cb) {
        io.execute(() -> post(cb, db.productDao().categoriesSync(uid())));
    }

    public void getProducts(Callback<List<ProductStock>> cb) {
        io.execute(() -> post(cb, db.productDao().allSync(uid())));
    }

    public void getProduct(String id, Callback<ProductStock> cb) {
        io.execute(() -> post(cb, db.productDao().stockOf(id)));
    }

    public void findByBarcode(String code, Callback<Product> cb) {
        io.execute(() -> post(cb, db.productDao().findByBarcode(uid(), code == null ? "" : code.trim())));
    }

    /** {@code openingStock} is only used when the product is new (it becomes an ADJUST movement). */
    public void saveProduct(Product p, double openingStock, Callback<Boolean> cb) {
        io.execute(() -> {
            long now = System.currentTimeMillis();
            boolean isNew = p.createdAt == 0;
            p.userId = uid();
            p.updatedAt = now;
            if (isNew) {
                p.createdAt = now;
            }
            p.synced = false;
            db.runInTransaction(() -> {
                db.productDao().insert(p);
                if (isNew && openingStock > 0) {
                    addMovement(p.id, StockMovement.ADJUST, openingStock, p.purchasePrice, "Opening stock");
                }
            });
            BizLogic.log(db, p.userId, "PRODUCT_SAVED", p.name);
            post(cb, true);
            SyncScheduler.syncNow(app);
        });
    }

    public void deleteProduct(String id, Callback<Boolean> cb) {
        io.execute(() -> {
            List<String> mIds = db.stockDao().idsForProduct(id);
            db.runInTransaction(() -> {
                db.stockDao().deleteForProduct(id);
                db.productDao().delete(id);
            });
            CloudSync.deleteBestEffort(uid(), CloudSync.MOVEMENTS, mIds);
            CloudSync.deleteBestEffort(uid(), CloudSync.PRODUCTS, java.util.Collections.singletonList(id));
            post(cb, true);
        });
    }

    /** Manual stock change: positive adds stock (Stock In), negative removes it (Stock Out). */
    public void adjustStock(String productId, double delta, String note, Callback<Boolean> cb) {
        io.execute(() -> {
            if (delta == 0) {
                post(cb, false);
                return;
            }
            addMovement(productId, delta > 0 ? StockMovement.IN : StockMovement.OUT, delta, 0, note);
            Product p = db.productDao().getById(productId);
            BizLogic.log(db, uid(), "STOCK_ADJUSTED", (p == null ? "" : p.name) + " " + delta);
            post(cb, true);
            SyncScheduler.syncNow(app);
        });
    }

    private void addMovement(String productId, String type, double qty, double unitPrice, String note) {
        long now = System.currentTimeMillis();
        StockMovement m = new StockMovement();
        m.userId = uid();
        m.productId = productId;
        m.type = type;
        m.qty = qty;
        m.unitPrice = unitPrice;
        m.note = note;
        m.date = DateUtil.today();
        m.createdAt = now;
        db.stockDao().insert(m);
    }

    public LiveData<List<StockMovement>> observeMovements(String productId) {
        return db.stockDao().observeForProduct(productId);
    }

    // ---------------------------------------------------------------- recurring expenses

    public LiveData<List<RecurringExpense>> observeRecurring() {
        return db.recurringDao().observe(uid());
    }

    public void saveRecurring(RecurringExpense r, Callback<Boolean> cb) {
        io.execute(() -> {
            r.userId = uid();
            if (r.createdAt == 0) {
                r.createdAt = System.currentTimeMillis();
            }
            r.synced = false;
            db.recurringDao().insert(r);
            post(cb, true);
            SyncScheduler.syncNow(app);
            runRecurringBlocking();
        });
    }

    public void deleteRecurring(String id) {
        io.execute(() -> {
            db.recurringDao().delete(id);
            CloudSync.deleteBestEffort(uid(), CloudSync.RECURRING, java.util.Collections.singletonList(id));
        });
    }

    /** Creates this month's invoice for every active recurring expense that is due. Returns how many. */
    public int runRecurringBlocking() {
        String uid = uid();
        String tag = DateUtil.monthTag(0);
        int today = DateUtil.dayOfMonth();
        int created = 0;
        for (RecurringExpense r : db.recurringDao().activeSync(uid)) {
            int due = Math.min(Math.max(r.dayOfMonth, 1), DateUtil.daysInMonth());
            if (today < due || tag.equals(r.lastRunTag)) {
                continue;
            }
            long now = System.currentTimeMillis();
            Invoice inv = new Invoice();
            inv.userId = uid;
            inv.vendorName = r.title;
            inv.date = DateUtil.today();
            inv.subtotal = r.amount;
            inv.total = r.amount;
            inv.categoryId = r.categoryId;
            inv.notes = "Recurring expense";
            inv.extractionSource = Invoice.SOURCE_MANUAL;
            inv.createdAt = now;
            inv.updatedAt = now;
            Party p = BizLogic.ensureParty(db, uid, Party.SUPPLIER, r.title);
            if (p != null) {
                inv.partyId = p.id;
            }
            db.invoiceDao().insert(inv);
            db.recurringDao().setLastRun(r.id, tag);
            BizLogic.log(db, uid, "RECURRING", r.title + " " + r.amount);
            created++;
        }
        if (created > 0) {
            SyncScheduler.syncNow(app);
        }
        return created;
    }

    // ---------------------------------------------------------------- activity and stats

    public LiveData<List<ActivityLog>> observeActivity() {
        return db.activityDao().observe(uid());
    }

    public void loadStats(Callback<BizStats> cb) {
        io.execute(() -> post(cb, BizStats.load(app, uid())));
    }

    /** One-time repair after the upgrade: links old purchase invoices to suppliers. */
    public void backfillOnce() {
        io.execute(() -> {
            com.talha.invoicesnap.util.PrefsManager prefs = new com.talha.invoicesnap.util.PrefsManager(app);
            if (!prefs.isSuppliersBackfilled()) {
                BizLogic.backfillSuppliers(db, uid());
                prefs.setSuppliersBackfilled(true);
                SyncScheduler.syncNow(app);
            }
        });
    }
}
