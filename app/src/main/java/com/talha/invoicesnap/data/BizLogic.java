package com.talha.invoicesnap.data;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Business rules that need the database: party linking, automatic stock updates, activity log. */
public final class BizLogic {

    private BizLogic() {
    }

    /** Finds a party by name (case-insensitive) or creates it. Returns null for a blank name. */
    public static Party ensureParty(AppDatabase db, String uid, String type, String name) {
        if (name == null || name.trim().isEmpty()) {
            return null;
        }
        String clean = name.trim();
        Party p = db.partyDao().findByName(uid, type, clean);
        if (p == null) {
            long now = System.currentTimeMillis();
            p = new Party();
            p.userId = uid;
            p.type = type;
            p.name = clean;
            p.createdAt = now;
            p.updatedAt = now;
            db.partyDao().insert(p);
        }
        return p;
    }

    public static String partyTypeFor(Invoice inv) {
        return Invoice.TYPE_SALES.equals(inv.type) ? Party.CUSTOMER : Party.SUPPLIER;
    }

    /**
     * Rebuilds the stock movements of one invoice. Purchases add stock for line items whose name matches
     * a product; sales remove stock for lines that carry a productId. Returns ids that no longer exist so the
     * caller can remove them from the cloud. Call inside a transaction.
     */
    public static List<String> applyStock(AppDatabase db, Invoice inv, List<LineItem> items) {
        List<String> old = db.stockDao().idsForInvoice(inv.id);
        db.stockDao().deleteForInvoice(inv.id);
        Set<String> keep = new HashSet<>();
        boolean sale = Invoice.TYPE_SALES.equals(inv.type);
        long now = System.currentTimeMillis();
        if (items != null) {
            for (int i = 0; i < items.size(); i++) {
                LineItem li = items.get(i);
                if (li.description == null || li.description.trim().isEmpty()) {
                    continue;
                }
                Product p = null;
                if (li.productId != null) {
                    p = db.productDao().getById(li.productId);
                }
                if (p == null && !sale) {
                    p = db.productDao().findByName(inv.userId, li.description.trim());
                }
                if (p == null) {
                    continue;
                }
                double qty = li.qty <= 0 ? 1 : li.qty;
                StockMovement m = new StockMovement();
                m.id = inv.id + "#" + i;
                m.userId = inv.userId;
                m.productId = p.id;
                m.type = sale ? StockMovement.OUT : StockMovement.IN;
                m.qty = sale ? -qty : qty;
                m.unitPrice = li.unitPrice;
                m.invoiceId = inv.id;
                m.note = (sale ? "Sale " : "Purchase ") + (inv.invoiceNo == null ? "" : "#" + inv.invoiceNo);
                m.date = inv.date;
                m.createdAt = now;
                db.stockDao().insert(m);
                keep.add(m.id);
                if (!sale && li.unitPrice > 0) {
                    p.purchasePrice = li.unitPrice;
                    p.updatedAt = now;
                    p.synced = false;
                    db.productDao().insert(p);
                }
            }
        }
        List<String> removed = new ArrayList<>();
        for (String id : old) {
            if (!keep.contains(id)) {
                removed.add(id);
            }
        }
        return removed;
    }

    public static void log(AppDatabase db, String uid, String action, String description) {
        ActivityLog l = new ActivityLog();
        l.userId = uid;
        l.action = action;
        l.description = description;
        l.createdAt = System.currentTimeMillis();
        db.activityDao().insert(l);
    }

    /** One-time: creates suppliers for old purchase invoices and links them. */
    public static int backfillSuppliers(AppDatabase db, String uid) {
        int n = 0;
        for (Invoice inv : db.invoiceDao().purchasesWithoutParty(uid)) {
            Party p = ensureParty(db, uid, Party.SUPPLIER, inv.vendorName);
            if (p != null) {
                db.invoiceDao().setParty(inv.id, p.id);
                n++;
            }
        }
        return n;
    }
}
