package com.talha.invoicesnap.data;

import android.content.Context;

import com.talha.invoicesnap.util.DateUtil;

import java.util.ArrayList;
import java.util.List;

/** Business numbers for the dashboard, reports, alerts and the assistant. Blocking: use a background thread. */
public class BizStats {

    public double salesMonth;
    public double purchasesMonth;
    public double salesLastMonth;
    public double purchasesLastMonth;
    public int salesCountMonth;
    public double receivables;
    public double payables;
    public int unpaidCount;
    public int overdueCount;
    public int lowStockCount;
    public double inventoryValue;
    public int productCount;
    /** Sales and purchases for the last 6 months, oldest first. */
    public final List<String> monthLabels = new ArrayList<>();
    public final List<Double> monthSales = new ArrayList<>();
    public final List<Double> monthPurchases = new ArrayList<>();

    public double profitMonth() {
        return salesMonth - purchasesMonth;
    }

    public double profitLastMonth() {
        return salesLastMonth - purchasesLastMonth;
    }

    public static BizStats load(Context context, String uid) {
        AppDatabase db = AppDatabase.get(context);
        InvoiceDao inv = db.invoiceDao();
        BizStats s = new BizStats();
        long[] tm = DateUtil.monthBounds(0);
        long[] lm = DateUtil.monthBounds(1);
        s.salesMonth = inv.sumByType(uid, Invoice.TYPE_SALES, tm[0], tm[1]);
        s.purchasesMonth = inv.sumByType(uid, Invoice.TYPE_PURCHASE, tm[0], tm[1]);
        s.salesLastMonth = inv.sumByType(uid, Invoice.TYPE_SALES, lm[0], lm[1]);
        s.purchasesLastMonth = inv.sumByType(uid, Invoice.TYPE_PURCHASE, lm[0], lm[1]);
        s.salesCountMonth = inv.countByType(uid, Invoice.TYPE_SALES, tm[0], tm[1]);
        s.receivables = inv.outstandingSync(uid, Invoice.TYPE_SALES);
        s.payables = inv.outstandingSync(uid, Invoice.TYPE_PURCHASE);
        List<Invoice> unpaid = inv.unpaidSync(uid, 1000);
        s.unpaidCount = unpaid.size();
        long today = DateUtil.today();
        for (Invoice i : unpaid) {
            if (i.dueDate > 0 && i.dueDate < today) {
                s.overdueCount++;
            }
        }
        List<ProductStock> products = db.productDao().allSync(uid);
        s.productCount = products.size();
        for (ProductStock p : products) {
            if (p.isLow()) {
                s.lowStockCount++;
            }
            if (p.stock > 0) {
                s.inventoryValue += p.stock * p.product.purchasePrice;
            }
        }
        for (int m = 5; m >= 0; m--) {
            long[] b = DateUtil.monthBounds(m);
            s.monthLabels.add(DateUtil.monthLabel(m));
            s.monthSales.add(inv.sumByType(uid, Invoice.TYPE_SALES, b[0], b[1]));
            s.monthPurchases.add(inv.sumByType(uid, Invoice.TYPE_PURCHASE, b[0], b[1]));
        }
        return s;
    }
}
