package com.talha.invoicesnap.smart;

import android.content.Context;

import com.talha.invoicesnap.data.AppDatabase;
import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.data.LineItem;
import com.talha.invoicesnap.data.Party;
import com.talha.invoicesnap.data.Payment;
import com.talha.invoicesnap.data.ProductQty;
import com.talha.invoicesnap.data.ProductStock;
import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reads the local database and runs {@link Analytics}. Blocking: call from a background thread. */
public final class SmartLoader {

    private static final long DAY = 24L * 60 * 60 * 1000;

    public static class Loaded {
        public Analytics.Input input;
        public Analytics.Result result;
        public final Map<String, Party> parties = new HashMap<>();
        public String uid;
    }

    private SmartLoader() {
    }

    public static Loaded load(Context context) {
        AppDatabase db = AppDatabase.get(context);
        String uid = AppRepository.get(context).uid();
        long now = System.currentTimeMillis();

        Loaded out = new Loaded();
        out.uid = uid;
        Analytics.Input in = new Analytics.Input();
        in.now = now;
        in.currency = new PrefsManager(context).getCurrency();
        for (Category c : db.categoryDao().getAll()) {
            in.categoryNames.put(c.id, c.name);
        }
        long[] cur = DateUtil.monthBounds(0);
        long[] prev = DateUtil.monthBounds(1);
        in.curFrom = cur[0];
        in.curTo = now;
        in.prevFrom = prev[0];
        in.prevTo = Math.min(prev[0] + (now - cur[0]), prev[1]);

        long since = now - 365 * DAY;
        Map<String, Long> dateOf = new HashMap<>();
        for (Invoice i : db.invoiceDao().sinceSync(uid, since)) {
            Analytics.Inv a = new Analytics.Inv();
            a.id = i.id;
            a.partyId = i.partyId;
            a.party = i.vendorName == null ? "" : i.vendorName;
            a.sales = Invoice.TYPE_SALES.equals(i.type);
            a.date = i.date;
            a.due = i.dueDate;
            a.total = i.total;
            a.outstanding = i.outstanding();
            a.categoryId = i.categoryId;
            in.invoices.add(a);
            dateOf.put(i.id, i.date);
        }
        for (Payment p : db.paymentDao().allSync(uid)) {
            Analytics.Pay a = new Analytics.Pay();
            a.invoiceId = p.invoiceId;
            a.date = p.date;
            a.amount = p.amount;
            in.payments.add(a);
        }
        for (ProductStock ps : db.productDao().allSync(uid)) {
            Analytics.Prod a = new Analytics.Prod();
            a.id = ps.product.id;
            a.name = ps.product.name;
            a.stock = ps.stock;
            a.reorderLevel = ps.product.reorderLevel;
            a.buy = ps.product.purchasePrice;
            a.sell = ps.product.sellingPrice;
            in.products.add(a);
        }
        for (ProductQty q : db.stockDao().outSince(uid, now - Analytics.LOOKBACK_DAYS * DAY)) {
            in.soldQty.put(q.productId, q.qty);
        }
        long linesFrom = Math.min(in.prevFrom, now - Analytics.LOOKBACK_DAYS * DAY);
        for (LineItem li : db.invoiceDao().salesItemsSync(uid, linesFrom, now)) {
            Long d = dateOf.get(li.invoiceId);
            if (d == null) {
                continue;
            }
            Analytics.SaleLine s = new Analytics.SaleLine();
            s.productId = li.productId;
            s.name = li.description;
            s.qty = li.qty;
            s.amount = li.amount;
            s.date = d;
            in.saleLines.add(s);
        }
        for (String type : new String[]{Party.CUSTOMER, Party.SUPPLIER}) {
            List<Party> list = db.partyDao().getAll(uid, type);
            for (Party p : list) {
                out.parties.put(p.id, p);
            }
        }
        out.input = in;
        out.result = Analytics.run(in);
        return out;
    }
}
