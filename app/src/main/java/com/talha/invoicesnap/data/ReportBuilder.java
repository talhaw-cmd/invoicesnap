package com.talha.invoicesnap.data;

import android.content.Context;

import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.MoneyUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Builds the business reports. Blocking: call from a background thread. */
public final class ReportBuilder {

    public static final String SALES = "SALES";
    public static final String PURCHASES = "PURCHASES";
    public static final String PNL = "PNL";
    public static final String INVENTORY = "INVENTORY";
    public static final String CUSTOMERS = "CUSTOMERS";
    public static final String SUPPLIERS = "SUPPLIERS";

    private ReportBuilder() {
    }

    private static String m(double v) {
        return MoneyUtil.plain(v);
    }

    public static ReportTable build(Context ctx, String kind, long from, long to, String periodLabel) {
        AppDatabase db = AppDatabase.get(ctx);
        InvoiceDao dao = db.invoiceDao();
        String uid = AppRepository.get(ctx).uid();
        String cur = new PrefsManager(ctx).getCurrency();
        ReportTable t = new ReportTable();
        t.subtitle = periodLabel + " (" + cur + ")";
        switch (kind) {
            case SALES:
            case PURCHASES: {
                boolean sales = SALES.equals(kind);
                t.title = sales ? "Sales report" : "Purchase and expense report";
                t.headers.add("Date");
                t.headers.add("Invoice");
                t.headers.add(sales ? "Customer" : "Supplier");
                t.headers.add("Status");
                t.headers.add("Total");
                t.headers.add("Paid");
                t.headers.add("Balance");
                double total = 0;
                double owed = 0;
                for (Invoice i : dao.betweenByType(uid, sales ? Invoice.TYPE_SALES : Invoice.TYPE_PURCHASE, from, to)) {
                    double paid = Invoice.STATUS_PAID.equals(i.status) ? i.total : i.paidAmount;
                    t.rows.add(new String[]{DateUtil.formatIso(i.date), nz(i.invoiceNo), nz(i.vendorName), i.status,
                            m(i.total), m(paid), m(i.outstanding())});
                    total += i.total;
                    owed += i.outstanding();
                }
                t.rows.add(new String[]{"TOTAL", "", "", "", m(total), "", m(owed)});
                break;
            }
            case PNL: {
                t.title = "Profit and loss";
                t.headers.add("Item");
                t.headers.add("Amount");
                double sales = dao.sumByType(uid, Invoice.TYPE_SALES, from, to);
                double tax = dao.taxByType(uid, Invoice.TYPE_SALES, from, to);
                double purchases = dao.sumByType(uid, Invoice.TYPE_PURCHASE, from, to);
                t.rows.add(new String[]{"Sales (including tax)", m(sales)});
                t.rows.add(new String[]{"  of which tax collected", m(tax)});
                t.rows.add(new String[]{"Purchases and expenses", m(purchases)});
                t.rows.add(new String[]{"PROFIT (sales - purchases and expenses)", m(sales - purchases)});
                t.rows.add(new String[]{"Received from customers", m(db.paymentDao().sumByTypeSync(uid, Invoice.TYPE_SALES, from, to))});
                t.rows.add(new String[]{"Paid to suppliers", m(db.paymentDao().sumByTypeSync(uid, Invoice.TYPE_PURCHASE, from, to))});
                t.rows.add(new String[]{"Still to receive (all time)", m(dao.outstandingSync(uid, Invoice.TYPE_SALES))});
                t.rows.add(new String[]{"Still to pay (all time)", m(dao.outstandingSync(uid, Invoice.TYPE_PURCHASE))});
                Map<String, String> names = new HashMap<>();
                for (Category c : db.categoryDao().getAll()) {
                    names.put(c.id, c.name);
                }
                t.rows.add(new String[]{"", ""});
                t.rows.add(new String[]{"EXPENSES BY CATEGORY", ""});
                for (CategoryTotal ct : dao.categoryTotalsSync(uid, from, to)) {
                    String n = names.get(ct.categoryId);
                    t.rows.add(new String[]{n == null ? "Other" : n, m(ct.total)});
                }
                break;
            }
            case INVENTORY: {
                t.title = "Inventory report";
                t.subtitle = "As of " + DateUtil.formatIso(DateUtil.today()) + " (" + cur + ")";
                for (String h : new String[]{"Product", "SKU", "Stock", "Unit", "Cost price", "Sell price", "Stock value", "Status"}) {
                    t.headers.add(h);
                }
                double value = 0;
                for (ProductStock ps : db.productDao().allSync(uid)) {
                    Product p = ps.product;
                    double v = Math.max(0, ps.stock) * p.purchasePrice;
                    value += v;
                    t.rows.add(new String[]{nz(p.name), nz(p.sku), m(ps.stock), nz(p.unit), m(p.purchasePrice),
                            m(p.sellingPrice), m(v), ps.isLow() ? "LOW STOCK" : "OK"});
                }
                t.rows.add(new String[]{"TOTAL VALUE", "", "", "", "", "", m(value), ""});
                break;
            }
            default: {
                boolean customers = CUSTOMERS.equals(kind);
                t.title = customers ? "Customer report" : "Supplier report";
                t.subtitle = "All time (" + cur + ")";
                for (String h : new String[]{"Name", "Phone", "Invoices", "Total", "Outstanding"}) {
                    t.headers.add(h);
                }
                List<PartyStat> list = db.partyDao().statsSync(uid, customers ? Party.CUSTOMER : Party.SUPPLIER);
                double total = 0;
                double owed = 0;
                for (PartyStat s : list) {
                    t.rows.add(new String[]{nz(s.name), nz(s.phone), String.valueOf(s.invoiceCount), m(s.total), m(s.outstanding)});
                    total += s.total;
                    owed += s.outstanding;
                }
                t.rows.add(new String[]{"TOTAL", "", "", m(total), m(owed)});
            }
        }
        return t;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
