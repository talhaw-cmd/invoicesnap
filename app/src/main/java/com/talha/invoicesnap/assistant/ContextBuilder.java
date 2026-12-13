package com.talha.invoicesnap.assistant;

import android.content.Context;

import com.talha.invoicesnap.data.AppDatabase;
import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.data.Budget;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.CategoryTotal;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.data.InvoiceDao;
import com.talha.invoicesnap.data.LineItem;
import com.talha.invoicesnap.data.VendorStat;
import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Retrieval step of the RAG pipeline. For one question it gathers:
 * 1) a facts pack of pre-computed totals (exact arithmetic is done here, not by the model),
 * 2) invoices that match words in the question (SQL search over vendor, number, notes, items),
 * 3) matching app-help chunks from the knowledge base.
 * Blocking: call from a background thread.
 */
public final class ContextBuilder {

    private static final Set<String> GENERIC = new HashSet<>(Arrays.asList(
            "invoice", "category", "budget", "vendor", "month", "week", "year", "report", "receipt",
            "expense", "bill", "money", "amount", "paid", "pay", "payment", "list", "latest", "recent",
            "scan", "app", "work", "use", "add", "delete", "edit", "save"));

    private ContextBuilder() {
    }

    /** Removes line breaks and angle brackets and caps length, since vendor names etc. are untrusted text. */
    static String clean(String s, int max) {
        if (s == null) {
            return "";
        }
        String t = s.replaceAll("[\\r\\n\\t<>]+", " ").replaceAll("\\s{2,}", " ").trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static String money(String cur, double v) {
        return String.format(Locale.US, "%s %,.2f", cur, v);
    }

    public static ChatContext build(Context context, KnowledgeBase kb, String question) {
        AppDatabase db = AppDatabase.get(context);
        InvoiceDao dao = db.invoiceDao();
        String uid = AppRepository.get(context).uid();
        String cur = new PrefsManager(context).getCurrency();
        ChatContext cc = new ChatContext();
        cc.currency = cur;

        Map<String, String> catNames = new HashMap<>();
        for (Category c : db.categoryDao().getAll()) {
            catNames.put(c.id, c.name);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Today: ").append(DateUtil.formatIso(DateUtil.today())).append('\n');
        sb.append("Currency: ").append(cur).append('\n');

        long[] tm = DateUtil.monthBounds(0);
        long[] lm = DateUtil.monthBounds(1);
        long far = DateUtil.farFuture();
        cc.thisMonth = dao.sumSync(uid, tm[0], tm[1]);
        cc.lastMonth = dao.sumSync(uid, lm[0], lm[1]);
        cc.invoiceCount = dao.countSync(uid, 0, far);
        sb.append("Total invoices stored: ").append(cc.invoiceCount).append('\n');
        sb.append("Spent this month (").append(DateUtil.monthLabel(0)).append("): ")
                .append(money(cur, cc.thisMonth)).append(" in ").append(dao.countSync(uid, tm[0], tm[1]))
                .append(" invoices\n");
        sb.append("Spent last month (").append(DateUtil.monthLabel(1)).append("): ")
                .append(money(cur, cc.lastMonth)).append(" in ").append(dao.countSync(uid, lm[0], lm[1]))
                .append(" invoices\n");
        sb.append("Spent in last 90 days: ").append(money(cur, dao.sumSync(uid, DateUtil.daysAgo(90), far))).append('\n');
        sb.append("Spent this year: ").append(money(cur, dao.sumSync(uid, DateUtil.startOfYear(), far))).append('\n');
        sb.append("Spent all time: ").append(money(cur, dao.sumSync(uid, 0, far))).append('\n');

        sb.append("\nSpending by category per month:\n");
        for (int m = 0; m < 6; m++) {
            long[] b = DateUtil.monthBounds(m);
            List<CategoryTotal> totals = dao.categoryTotalsSync(uid, b[0], b[1]);
            if (totals.isEmpty()) {
                continue;
            }
            sb.append(DateUtil.monthLabel(m)).append(": ");
            for (int i = 0; i < totals.size(); i++) {
                CategoryTotal t = totals.get(i);
                String n = catNames.get(t.categoryId);
                sb.append(i > 0 ? "; " : "").append(clean(n == null ? "Other" : n, 40)).append(" ")
                        .append(money(cur, t.total));
                if (m == 0 && i == 0) {
                    cc.topCategory = clean(n == null ? "Other" : n, 40);
                }
            }
            sb.append('\n');
        }

        sb.append("\nTop vendors (last 90 days):\n");
        for (VendorStat v : dao.topVendorsSync(uid, DateUtil.daysAgo(90), far, 5)) {
            sb.append("- ").append(clean(v.name, 40)).append(": ").append(money(cur, v.total))
                    .append(" in ").append(v.count).append(" invoices\n");
        }

        sb.append("\nMost recent invoices:\n");
        for (Invoice inv : dao.recentSync(uid, 10)) {
            sb.append("- ").append(describe(inv, catNames)).append('\n');
        }

        List<Budget> budgets = db.budgetDao().getAll();
        if (!budgets.isEmpty()) {
            Map<String, Double> spent = new HashMap<>();
            for (CategoryTotal t : dao.categoryTotalsSync(uid, tm[0], tm[1])) {
                spent.put(t.categoryId, t.total);
            }
            sb.append("\nBudgets this month:\n");
            for (Budget b : budgets) {
                String n = catNames.get(b.categoryId);
                if (n == null) {
                    continue;
                }
                Double s = spent.get(b.categoryId);
                double sp = s == null ? 0 : s;
                sb.append("- ").append(clean(n, 40)).append(": spent ").append(money(cur, sp)).append(" of ")
                        .append(money(cur, b.monthlyLimit)).append(" (")
                        .append(Math.round(b.monthlyLimit > 0 ? sp / b.monthlyLimit * 100 : 0)).append("%)\n");
            }
        }

        appendBusiness(sb, context, db, dao, uid, cur);
        try {
            com.talha.invoicesnap.smart.SmartLoader.Loaded smart = com.talha.invoicesnap.smart.SmartLoader.load(context);
            sb.append("\nSmart analysis (rule-based forecasts and findings; use these to answer why/forecast/risk/reorder questions):\n")
                    .append(com.talha.invoicesnap.smart.Analytics.facts(smart.result, cur));
        } catch (Exception ignored) {
            // the chat still works without the extra analysis
        }

        // --- retrieval of matching invoices
        java.util.LinkedHashSet<String> tokens = Tokenizer.tokens(question);
        Map<String, Invoice> found = new LinkedHashMap<>();
        Map<String, Integer> hitCount = new HashMap<>();
        for (String tok : tokens) {
            if (GENERIC.contains(tok)) {
                continue;
            }
            for (Invoice inv : dao.searchToken(uid, tok)) {
                found.put(inv.id, inv);
                Integer n = hitCount.get(inv.id);
                hitCount.put(inv.id, n == null ? 1 : n + 1);
            }
        }
        for (Map.Entry<String, String> e : catNames.entrySet()) {
            java.util.Set<String> nameTokens = Tokenizer.tokens(e.getValue());
            for (String nt : nameTokens) {
                if (tokens.contains(nt) && !GENERIC.contains(nt)) {
                    for (Invoice inv : dao.byCategory(uid, e.getKey())) {
                        found.put(inv.id, inv);
                        Integer n = hitCount.get(inv.id);
                        hitCount.put(inv.id, n == null ? 1 : n + 1);
                    }
                    break;
                }
            }
        }
        List<Invoice> ranked = new ArrayList<>(found.values());
        java.util.Collections.sort(ranked, (a, b) -> {
            int c = Integer.compare(hitCount.get(b.id), hitCount.get(a.id));
            return c != 0 ? c : Long.compare(b.date, a.date);
        });
        if (ranked.size() > 8) {
            ranked = new ArrayList<>(ranked.subList(0, 8));
        }
        if (!ranked.isEmpty()) {
            sb.append("\nInvoices matching the question:\n");
            for (Invoice inv : ranked) {
                String line = describe(inv, catNames);
                StringBuilder items = new StringBuilder();
                List<LineItem> li = dao.itemsFor(inv.id);
                for (int i = 0; i < li.size() && i < 5; i++) {
                    items.append(i > 0 ? ", " : "").append(clean(li.get(i).description, 30)).append(" x")
                            .append(trimNum(li.get(i).qty)).append(" @").append(trimNum(li.get(i).unitPrice));
                }
                sb.append("- ").append(line);
                if (items.length() > 0) {
                    sb.append(" | items: ").append(items);
                }
                sb.append('\n');
                cc.related.add(inv);
                cc.relatedLines.add(line);
            }
        }

        // --- retrieval of app help
        List<KnowledgeBase.Hit> hits = kb.search(question, 2, 2.5);
        if (!hits.isEmpty()) {
            sb.append("\nApp help:\n");
            for (KnowledgeBase.Hit h : hits) {
                sb.append("[").append(h.chunk.title).append("] ").append(h.chunk.body.replace('\n', ' ')).append('\n');
                cc.helpHits.add(h);
            }
        }
        cc.text = sb.toString();
        return cc;
    }

    /** Sales, profit, receivables, payables, customers, suppliers and stock: all pre-computed here. */
    private static void appendBusiness(StringBuilder sb, Context context, AppDatabase db, InvoiceDao dao,
                                       String uid, String cur) {
        com.talha.invoicesnap.data.BizStats s = com.talha.invoicesnap.data.BizStats.load(context, uid);
        sb.append("\nBusiness summary (sales invoices are separate from the 'Spent' figures above, which are purchases and expenses):\n");
        sb.append("Sales this month: ").append(money(cur, s.salesMonth)).append(" in ").append(s.salesCountMonth).append(" invoices\n");
        sb.append("Sales last month: ").append(money(cur, s.salesLastMonth)).append('\n');
        sb.append("Purchases and expenses this month: ").append(money(cur, s.purchasesMonth)).append('\n');
        sb.append("Profit this month (sales minus purchases and expenses): ").append(money(cur, s.profitMonth())).append('\n');
        sb.append("Profit last month: ").append(money(cur, s.profitLastMonth())).append('\n');
        sb.append("Customers still owe the business (receivables): ").append(money(cur, s.receivables)).append('\n');
        sb.append("The business still owes suppliers (payables): ").append(money(cur, s.payables)).append('\n');
        sb.append("Unpaid invoices: ").append(s.unpaidCount).append(", of which overdue: ").append(s.overdueCount).append('\n');
        sb.append("Products: ").append(s.productCount).append(", low or out of stock: ").append(s.lowStockCount)
                .append(", stock value at cost: ").append(money(cur, s.inventoryValue)).append('\n');
        List<com.talha.invoicesnap.data.PartyStat> custs = db.partyDao().topSync(uid, com.talha.invoicesnap.data.Party.CUSTOMER, 5);
        if (!custs.isEmpty()) {
            sb.append("Top customers by sales:\n");
            for (com.talha.invoicesnap.data.PartyStat c : custs) {
                sb.append("- ").append(clean(c.name, 40)).append(": ").append(money(cur, c.total))
                        .append(", owes ").append(money(cur, c.outstanding)).append('\n');
            }
        }
        List<com.talha.invoicesnap.data.PartyStat> sups = db.partyDao().topSync(uid, com.talha.invoicesnap.data.Party.SUPPLIER, 5);
        if (!sups.isEmpty()) {
            sb.append("Top suppliers by purchases:\n");
            for (com.talha.invoicesnap.data.PartyStat c : sups) {
                sb.append("- ").append(clean(c.name, 40)).append(": ").append(money(cur, c.total))
                        .append(", business owes ").append(money(cur, c.outstanding)).append('\n');
            }
        }
        int shown = 0;
        StringBuilder low = new StringBuilder();
        for (com.talha.invoicesnap.data.ProductStock ps : db.productDao().allSync(uid)) {
            if (ps.isLow() && shown++ < 8) {
                low.append("- ").append(clean(ps.product.name, 40)).append(": ").append(trimNum(ps.stock))
                        .append(" left (reorder at ").append(trimNum(ps.product.reorderLevel)).append(")\n");
            }
        }
        if (low.length() > 0) {
            sb.append("Low stock products:\n").append(low);
        }
        long today = DateUtil.today();
        StringBuilder due = new StringBuilder();
        int n = 0;
        for (Invoice i : dao.unpaidSync(uid, 200)) {
            if (n++ >= 8) {
                break;
            }
            due.append("- ").append(Invoice.TYPE_SALES.equals(i.type) ? "SALE to " : "PURCHASE from ")
                    .append(clean(i.vendorName == null || i.vendorName.isEmpty() ? "unknown" : i.vendorName, 40))
                    .append(" ").append(money(cur, i.outstanding())).append(" outstanding")
                    .append(i.dueDate > 0 ? ", due " + DateUtil.formatIso(i.dueDate) + (i.dueDate < today ? " (OVERDUE)" : "") : "")
                    .append('\n');
        }
        if (due.length() > 0) {
            sb.append("Unpaid invoices:\n").append(due);
        }
    }

    private static String describe(Invoice inv, Map<String, String> catNames) {
        String n = catNames.get(inv.categoryId);
        StringBuilder sb = new StringBuilder();
        sb.append(Invoice.TYPE_SALES.equals(inv.type) ? "SALE " : "PURCHASE ");
        sb.append(DateUtil.formatIso(inv.date)).append(' ')
                .append(clean(inv.vendorName == null || inv.vendorName.isEmpty() ? "Unknown vendor" : inv.vendorName, 40))
                .append(' ').append(String.format(Locale.US, "%s %,.2f", inv.currency == null ? "" : inv.currency, inv.total))
                .append(" [").append(clean(n == null ? "Other" : n, 30)).append("]");
        if (inv.invoiceNo != null && !inv.invoiceNo.isEmpty()) {
            sb.append(" #").append(clean(inv.invoiceNo, 20));
        }
        if (inv.notes != null && !inv.notes.isEmpty()) {
            sb.append(" note: ").append(clean(inv.notes, 60));
        }
        return sb.toString();
    }

    private static String trimNum(double d) {
        return d == Math.floor(d) ? String.valueOf((long) d) : String.format(Locale.US, "%.2f", d);
    }
}
