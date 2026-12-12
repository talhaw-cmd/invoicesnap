package com.talha.invoicesnap.insights;

import android.content.Context;

import com.talha.invoicesnap.data.AppDatabase;
import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.data.Budget;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.CategoryTotal;
import com.talha.invoicesnap.data.InvoiceDao;
import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reads the database and runs {@link InsightsEngine}. Blocking: call from a background thread. */
public final class InsightsLoader {

    private InsightsLoader() {
    }

    public static List<Insight> load(Context context) {
        AppDatabase db = AppDatabase.get(context);
        InvoiceDao dao = db.invoiceDao();
        String uid = AppRepository.get(context).uid();

        InsightsEngine.Input in = new InsightsEngine.Input();
        in.monthTag = DateUtil.monthTag(0);
        in.currency = new PrefsManager(context).getCurrency();
        in.dayOfMonth = DateUtil.dayOfMonth();
        in.daysInMonth = DateUtil.daysInMonth();
        for (Category c : db.categoryDao().getAll()) {
            in.categoryNames.put(c.id, c.name);
        }
        long[] tm = DateUtil.monthBounds(0);
        for (CategoryTotal t : dao.categoryTotalsSync(uid, tm[0], tm[1])) {
            in.spentThisMonth.put(t.categoryId == null ? "cat_other" : t.categoryId, t.total);
        }
        for (int m = 1; m <= 3; m++) {
            long[] b = DateUtil.monthBounds(m);
            Map<String, Double> map = new HashMap<>();
            for (CategoryTotal t : dao.categoryTotalsSync(uid, b[0], b[1])) {
                map.put(t.categoryId == null ? "cat_other" : t.categoryId, t.total);
            }
            in.priorMonths.add(map);
        }
        for (Budget b : db.budgetDao().getAll()) {
            if (in.categoryNames.containsKey(b.categoryId)) {
                in.budgets.put(b.categoryId, b.monthlyLimit);
            }
        }
        in.prices = dao.itemPricesSince(uid, DateUtil.daysAgo(120));
        List<Insight> all = new java.util.ArrayList<>(InsightsEngine.compute(in));
        List<BizInsights.Stock> stock = new java.util.ArrayList<>();
        for (com.talha.invoicesnap.data.ProductStock ps : db.productDao().allSync(uid)) {
            stock.add(new BizInsights.Stock(ps.product.id, ps.product.name, ps.stock, ps.product.reorderLevel));
        }
        List<BizInsights.Due> dues = new java.util.ArrayList<>();
        for (com.talha.invoicesnap.data.Invoice i : dao.unpaidSync(uid, 500)) {
            dues.add(new BizInsights.Due(i.id, i.vendorName,
                    com.talha.invoicesnap.data.Invoice.TYPE_SALES.equals(i.type), i.outstanding(), i.dueDate));
        }
        all.addAll(0, BizInsights.compute(stock, dues, DateUtil.today(), in.monthTag, in.currency));
        return all;
    }
}
