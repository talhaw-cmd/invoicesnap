package com.talha.invoicesnap.smart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The "smart" business analytics, as plain Java (no Android classes) so it can be unit tested.
 * Every number is computed by rules from the user's own data; Gemini is only used afterwards to
 * explain the results in words.
 *
 * Contains: cash-flow forecast, anomaly detection, customer payment behaviour and risk,
 * reorder suggestions, margin checks and the "why did it change" comparison.
 */
public final class Analytics {

    private static final long DAY = 24L * 60 * 60 * 1000;
    /** How many days of sales history the per-day averages use. */
    public static final int LOOKBACK_DAYS = 60;

    private Analytics() {
    }

    // ------------------------------------------------------------------ input

    public static class Inv {
        public String id;
        public String partyId;
        public String party = "";
        public boolean sales;
        public long date;
        public long due;
        public double total;
        /** Money still owed; 0 when fully paid. */
        public double outstanding;
        public String categoryId;
    }

    public static class Pay {
        public String invoiceId;
        public long date;
        public double amount;
    }

    public static class Prod {
        public String id;
        public String name;
        public double stock;
        public double reorderLevel;
        public double buy;
        public double sell;
    }

    /** One sold line: used for margins and for "which product changed". */
    public static class SaleLine {
        public String productId;
        public String name;
        public double qty;
        public double amount;
        public long date;
    }

    public static class Input {
        public long now;
        public String currency = "PKR";
        public List<Inv> invoices = new ArrayList<>();
        public List<Pay> payments = new ArrayList<>();
        public List<Prod> products = new ArrayList<>();
        /** Units sold per product id during the last {@link #LOOKBACK_DAYS} days. */
        public Map<String, Double> soldQty = new HashMap<>();
        public List<SaleLine> saleLines = new ArrayList<>();
        public Map<String, String> categoryNames = new HashMap<>();
        /** Current period (this month so far) and the same number of days last month. */
        public long curFrom;
        public long curTo;
        public long prevFrom;
        public long prevTo;
    }

    // ----------------------------------------------------------------- output

    public static class Forecast {
        public int days;
        public double inReceivables;
        public double inNewSales;
        public double outPayables;
        public double outNewPurchases;
        public final List<String> notes = new ArrayList<>();

        public double in() {
            return inReceivables + inNewSales;
        }

        public double out() {
            return outPayables + outNewPurchases;
        }

        public double net() {
            return in() - out();
        }
    }

    public static final String ALERT = "ALERT";
    public static final String WARNING = "WARNING";
    public static final String INFO = "INFO";

    public static class Finding {
        public String level;
        public String title;
        public String detail;
        /** Invoice or product id the finding is about, may be null. */
        public String ref;

        Finding(String level, String title, String detail, String ref) {
            this.level = level;
            this.title = title;
            this.detail = detail;
            this.ref = ref;
        }
    }

    public static class Risk {
        public String partyId;
        public String name;
        public double outstanding;
        public double avgDelayDays;
        public int overdueCount;
        public int invoiceCount;
        /** 0 (safe) .. 100 (very risky). */
        public int score;
        public String label;
        /** Oldest overdue (or earliest due) open invoice, for the reminder text. */
        public String openInvoiceId;
        public long openDue;
    }

    public static class Reorder {
        public String productId;
        public String name;
        public double stock;
        public double perDay;
        public double daysLeft;
        public double suggestQty;
    }

    public static class Margin {
        public String productId;
        public String name;
        public double buy;
        public double sell;
        /** Average real selling price over the last sales, 0 when unknown. */
        public double realized;
        public double marginPct;
        public boolean belowCost;
    }

    public static class Why {
        public double salesNow;
        public double salesPrev;
        public double purchNow;
        public double purchPrev;
        public final List<String> drivers = new ArrayList<>();

        public double profitNow() {
            return salesNow - purchNow;
        }

        public double profitPrev() {
            return salesPrev - purchPrev;
        }
    }

    public static class Result {
        public Forecast f30;
        public Forecast f60;
        public final List<Finding> anomalies = new ArrayList<>();
        public final List<Risk> risks = new ArrayList<>();
        public final List<Reorder> reorders = new ArrayList<>();
        public final List<Margin> margins = new ArrayList<>();
        public Why why;
    }

    public static Result run(Input in) {
        Result r = new Result();
        r.risks.addAll(risks(in));
        r.f30 = forecast(in, 30, r.risks);
        r.f60 = forecast(in, 60, r.risks);
        r.anomalies.addAll(anomalies(in));
        r.reorders.addAll(reorders(in));
        r.margins.addAll(margins(in));
        r.why = why(in);
        return r;
    }

    // --------------------------------------------------------------- forecast

    public static Forecast forecast(Input in, int days, List<Risk> risks) {
        Forecast f = new Forecast();
        f.days = days;
        Map<String, Risk> byParty = new HashMap<>();
        for (Risk r : risks) {
            byParty.put(r.partyId, r);
        }
        long since = in.now - LOOKBACK_DAYS * DAY;
        double sales = 0;
        double salesPaid = 0;
        double purch = 0;
        double purchPaid = 0;
        for (Inv i : in.invoices) {
            if (i.date < since || i.date > in.now) {
                continue;
            }
            if (i.sales) {
                sales += i.total;
                salesPaid += Math.max(0, i.total - i.outstanding);
            } else {
                purch += i.total;
                purchPaid += Math.max(0, i.total - i.outstanding);
            }
        }
        double paidShareS = sales > 0 ? salesPaid / sales : 1;
        double paidShareP = purch > 0 ? purchPaid / purch : 1;
        f.inNewSales = sales / LOOKBACK_DAYS * days * paidShareS;
        f.outNewPurchases = purch / LOOKBACK_DAYS * days * paidShareP;

        long end = in.now + days * DAY;
        for (Inv i : in.invoices) {
            if (i.outstanding <= 0) {
                continue;
            }
            long basis = i.due > 0 ? i.due : i.date + 30 * DAY;
            if (i.sales) {
                Risk r = byParty.get(i.partyId);
                long expected = basis + (r == null ? 0 : (long) (Math.max(0, r.avgDelayDays) * DAY));
                double weight = r != null && r.score >= 60 ? 0.6 : 1.0;
                if (expected < in.now) {
                    f.inReceivables += i.outstanding * 0.5;
                } else if (expected <= end) {
                    f.inReceivables += i.outstanding * weight;
                }
            } else if (basis <= end) {
                f.outPayables += i.outstanding;
            }
        }
        f.notes.add("New sales and purchases are assumed to continue at the average of the last "
                + LOOKBACK_DAYS + " days (only the paid part counts as cash).");
        f.notes.add("Unpaid invoices count when due inside the period; overdue customer money counts at 50%, "
                + "and risky customers at 60%.");
        return f;
    }

    // -------------------------------------------------------------- anomalies

    public static List<Finding> anomalies(Input in) {
        List<Finding> out = new ArrayList<>();
        long recent = in.now - 90 * DAY;
        List<Inv> purchases = new ArrayList<>();
        for (Inv i : in.invoices) {
            if (!i.sales && i.date >= recent) {
                purchases.add(i);
            }
        }
        Collections.sort(purchases, (a, b) -> Long.compare(a.date, b.date));

        // 1. Possible duplicates: same vendor, same amount, within 3 days.
        Map<String, Inv> last = new HashMap<>();
        for (Inv i : purchases) {
            if (i.party == null || i.party.trim().isEmpty() || i.total <= 0) {
                continue;
            }
            String key = i.party.trim().toLowerCase(Locale.ROOT) + "|" + Math.round(i.total * 100);
            Inv prev = last.get(key);
            if (prev != null && Math.abs(i.date - prev.date) <= 3 * DAY) {
                out.add(new Finding(WARNING, "Possible duplicate: " + i.party,
                        money(in.currency, i.total) + " appears twice within 3 days. Check you did not scan it twice.",
                        i.id));
            }
            last.put(key, i);
        }

        // 2. Unusually large expense for its category (median + MAD rule), checked for the last 30 days.
        Map<String, List<Inv>> byCat = new HashMap<>();
        for (Inv i : purchases) {
            String c = i.categoryId == null ? "cat_other" : i.categoryId;
            List<Inv> l = byCat.get(c);
            if (l == null) {
                l = new ArrayList<>();
                byCat.put(c, l);
            }
            l.add(i);
        }
        long checkFrom = in.now - 30 * DAY;
        for (Map.Entry<String, List<Inv>> e : byCat.entrySet()) {
            List<Inv> group = e.getValue();
            if (group.size() < 6) {
                continue;
            }
            for (Inv i : group) {
                if (i.date < checkFrom) {
                    continue;
                }
                List<Double> others = new ArrayList<>();
                for (Inv o : group) {
                    if (o != i) {
                        others.add(o.total);
                    }
                }
                double med = median(others);
                List<Double> dev = new ArrayList<>();
                for (double v : others) {
                    dev.add(Math.abs(v - med));
                }
                double mad = median(dev);
                double limit = med + 3 * Math.max(1.4826 * mad, 0.15 * med);
                if (i.total > limit && i.total > 1.5 * med) {
                    String cat = in.categoryNames.get(e.getKey());
                    out.add(new Finding(WARNING,
                            "Unusually large " + (cat == null ? "expense" : cat.toLowerCase(Locale.ROOT) + " expense"),
                            money(in.currency, i.total) + (i.party == null || i.party.isEmpty() ? "" : " at " + i.party)
                                    + " is far above your usual " + money(in.currency, med) + ".",
                            i.id));
                }
            }
        }
        return out;
    }

    // ---------------------------------------------------- customer behaviour

    public static List<Risk> risks(Input in) {
        Map<String, List<Inv>> byParty = new HashMap<>();
        for (Inv i : in.invoices) {
            if (i.sales && i.partyId != null) {
                List<Inv> l = byParty.get(i.partyId);
                if (l == null) {
                    l = new ArrayList<>();
                    byParty.put(i.partyId, l);
                }
                l.add(i);
            }
        }
        Map<String, Long> lastPay = new HashMap<>();
        for (Pay p : in.payments) {
            Long cur = lastPay.get(p.invoiceId);
            if (cur == null || p.date > cur) {
                lastPay.put(p.invoiceId, p.date);
            }
        }
        List<Risk> out = new ArrayList<>();
        for (Map.Entry<String, List<Inv>> e : byParty.entrySet()) {
            double delaySum = 0;
            int delayN = 0;
            int overdue = 0;
            double outstanding = 0;
            double total = 0;
            Inv open = null;
            for (Inv i : e.getValue()) {
                total += i.total;
                outstanding += i.outstanding;
                long basis = i.due > 0 ? i.due : i.date;
                if (i.outstanding <= 0) {
                    Long paidOn = lastPay.get(i.id);
                    delaySum += paidOn == null ? 0 : Math.max(0, (paidOn - basis) / (double) DAY);
                    delayN++;
                } else {
                    if (i.due > 0 && i.due < in.now) {
                        overdue++;
                        delaySum += (in.now - i.due) / (double) DAY;
                        delayN++;
                    }
                    if (open == null || (i.due > 0 && (open.due == 0 || i.due < open.due))) {
                        open = i;
                    }
                }
            }
            double avg = delayN == 0 ? 0 : delaySum / delayN;
            double delayF = Math.min(avg / 30.0, 1);
            double overF = Math.min(overdue / 3.0, 1);
            double outF = total > 0 ? Math.min(outstanding / total, 1) : 0;
            int score = (int) Math.round(100 * (0.5 * delayF + 0.3 * overF + 0.2 * outF));
            if (outstanding <= 0 && score < 30) {
                continue;
            }
            Risk r = new Risk();
            r.partyId = e.getKey();
            r.name = e.getValue().get(0).party;
            r.outstanding = outstanding;
            r.avgDelayDays = avg;
            r.overdueCount = overdue;
            r.invoiceCount = e.getValue().size();
            r.score = score;
            r.label = score < 30 ? "Low" : score < 60 ? "Medium" : "High";
            if (open != null) {
                r.openInvoiceId = open.id;
                r.openDue = open.due;
            }
            out.add(r);
        }
        Collections.sort(out, (a, b) -> {
            int c = Integer.compare(b.score, a.score);
            return c != 0 ? c : Double.compare(b.outstanding, a.outstanding);
        });
        return out;
    }

    // ---------------------------------------------------------------- reorder

    public static List<Reorder> reorders(Input in) {
        List<Reorder> out = new ArrayList<>();
        for (Prod p : in.products) {
            Double sold = in.soldQty.get(p.id);
            if (sold == null || sold <= 0) {
                continue;
            }
            double perDay = sold / LOOKBACK_DAYS;
            double daysLeft = p.stock <= 0 ? 0 : p.stock / perDay;
            if (daysLeft > 14) {
                continue;
            }
            Reorder r = new Reorder();
            r.productId = p.id;
            r.name = p.name;
            r.stock = p.stock;
            r.perDay = perDay;
            r.daysLeft = daysLeft;
            r.suggestQty = Math.max(1, Math.ceil(perDay * 30 - p.stock));
            out.add(r);
        }
        Collections.sort(out, (a, b) -> Double.compare(a.daysLeft, b.daysLeft));
        return out;
    }

    // ----------------------------------------------------------------- margin

    public static List<Margin> margins(Input in) {
        Map<String, double[]> sold = new HashMap<>();
        for (SaleLine l : in.saleLines) {
            if (l.productId == null || l.qty <= 0 || l.date < in.now - LOOKBACK_DAYS * DAY) {
                continue;
            }
            double[] a = sold.get(l.productId);
            if (a == null) {
                a = new double[2];
                sold.put(l.productId, a);
            }
            a[0] += l.amount;
            a[1] += l.qty;
        }
        List<Margin> out = new ArrayList<>();
        for (Prod p : in.products) {
            if (p.buy <= 0) {
                continue;
            }
            double[] a = sold.get(p.id);
            double realized = a != null && a[1] > 0 ? a[0] / a[1] : 0;
            double price = realized > 0 ? realized : p.sell;
            if (price <= 0) {
                continue;
            }
            double pct = (price - p.buy) / price * 100.0;
            if (pct >= 20) {
                continue;
            }
            Margin m = new Margin();
            m.productId = p.id;
            m.name = p.name;
            m.buy = p.buy;
            m.sell = p.sell;
            m.realized = realized;
            m.marginPct = pct;
            m.belowCost = price < p.buy;
            out.add(m);
        }
        Collections.sort(out, (a, b) -> Double.compare(a.marginPct, b.marginPct));
        return out.size() > 8 ? new ArrayList<>(out.subList(0, 8)) : out;
    }

    // -------------------------------------------------------------------- why

    /** Compares this month so far with the same number of days last month and names the biggest movers. */
    public static Why why(Input in) {
        Why w = new Why();
        Map<String, Double> catNow = new HashMap<>();
        Map<String, Double> catPrev = new HashMap<>();
        Map<String, Double> custNow = new HashMap<>();
        Map<String, Double> custPrev = new HashMap<>();
        int salesCountNow = 0;
        int salesCountPrev = 0;
        for (Inv i : in.invoices) {
            boolean cur = i.date >= in.curFrom && i.date <= in.curTo;
            boolean prev = i.date >= in.prevFrom && i.date <= in.prevTo;
            if (!cur && !prev) {
                continue;
            }
            if (i.sales) {
                String who = i.party == null || i.party.isEmpty() ? "Walk-in customers" : i.party;
                if (cur) {
                    w.salesNow += i.total;
                    salesCountNow++;
                    add(custNow, who, i.total);
                } else {
                    w.salesPrev += i.total;
                    salesCountPrev++;
                    add(custPrev, who, i.total);
                }
            } else {
                String cat = in.categoryNames.get(i.categoryId == null ? "cat_other" : i.categoryId);
                cat = cat == null ? "Other" : cat;
                if (cur) {
                    w.purchNow += i.total;
                    add(catNow, cat, i.total);
                } else {
                    w.purchPrev += i.total;
                    add(catPrev, cat, i.total);
                }
            }
        }
        Map<String, Double> prodNow = new HashMap<>();
        Map<String, Double> prodPrev = new HashMap<>();
        for (SaleLine l : in.saleLines) {
            String name = l.name == null || l.name.isEmpty() ? "Other items" : l.name;
            if (l.date >= in.curFrom && l.date <= in.curTo) {
                add(prodNow, name, l.amount);
            } else if (l.date >= in.prevFrom && l.date <= in.prevTo) {
                add(prodPrev, name, l.amount);
            }
        }
        String cur = in.currency;
        w.drivers.add("Sales " + money(cur, w.salesNow) + " vs " + money(cur, w.salesPrev) + " ("
                + pct(w.salesNow, w.salesPrev) + "), " + salesCountNow + " invoices vs " + salesCountPrev + ".");
        w.drivers.add("Purchases and expenses " + money(cur, w.purchNow) + " vs " + money(cur, w.purchPrev)
                + " (" + pct(w.purchNow, w.purchPrev) + ").");
        w.drivers.add("Profit " + money(cur, w.profitNow()) + " vs " + money(cur, w.profitPrev()) + ".");
        movers(w.drivers, "Expense category", catNow, catPrev, cur, true);
        movers(w.drivers, "Customer", custNow, custPrev, cur, false);
        movers(w.drivers, "Product", prodNow, prodPrev, cur, false);
        return w;
    }

    private static void movers(List<String> out, String label, Map<String, Double> now, Map<String, Double> prev,
                               String cur, boolean costs) {
        Map<String, Double> delta = new HashMap<>();
        for (Map.Entry<String, Double> e : now.entrySet()) {
            delta.put(e.getKey(), e.getValue() - (prev.containsKey(e.getKey()) ? prev.get(e.getKey()) : 0));
        }
        for (Map.Entry<String, Double> e : prev.entrySet()) {
            if (!now.containsKey(e.getKey())) {
                delta.put(e.getKey(), -e.getValue());
            }
        }
        List<Map.Entry<String, Double>> list = new ArrayList<>(delta.entrySet());
        Collections.sort(list, (a, b) -> Double.compare(Math.abs(b.getValue()), Math.abs(a.getValue())));
        int shown = 0;
        for (Map.Entry<String, Double> e : list) {
            if (shown >= 2 || Math.abs(e.getValue()) < 1) {
                break;
            }
            boolean up = e.getValue() > 0;
            out.add(label + " " + e.getKey() + (up ? " went up by " : " went down by ")
                    + money(cur, Math.abs(e.getValue()))
                    + (costs ? (up ? " (hurts profit)" : " (helps profit)") : (up ? " (helps profit)" : " (hurts profit)"))
                    + ".");
            shown++;
        }
    }

    // ------------------------------------------------------------------ text

    /** Compact plain-text version of the results, for the chat context and the Gemini report prompt. */
    public static String facts(Result r, String cur) {
        StringBuilder sb = new StringBuilder();
        sb.append("Cash forecast next 30 days: money in ").append(money(cur, r.f30.in())).append(", money out ")
                .append(money(cur, r.f30.out())).append(", net ").append(money(cur, r.f30.net())).append('\n');
        sb.append("Cash forecast next 60 days: money in ").append(money(cur, r.f60.in())).append(", money out ")
                .append(money(cur, r.f60.out())).append(", net ").append(money(cur, r.f60.net())).append('\n');
        if (!r.risks.isEmpty()) {
            sb.append("Customer payment risk (score 0-100):\n");
            for (int i = 0; i < r.risks.size() && i < 5; i++) {
                Risk k = r.risks.get(i);
                sb.append("- ").append(k.name).append(": ").append(k.label).append(" risk (").append(k.score)
                        .append("), owes ").append(money(cur, k.outstanding)).append(", pays about ")
                        .append(Math.round(k.avgDelayDays)).append(" days late on average\n");
            }
        }
        if (!r.anomalies.isEmpty()) {
            sb.append("Unusual things found:\n");
            for (int i = 0; i < r.anomalies.size() && i < 4; i++) {
                sb.append("- ").append(r.anomalies.get(i).title).append(": ").append(r.anomalies.get(i).detail).append('\n');
            }
        }
        if (!r.reorders.isEmpty()) {
            sb.append("Reorder suggestions:\n");
            for (int i = 0; i < r.reorders.size() && i < 5; i++) {
                Reorder k = r.reorders.get(i);
                sb.append("- ").append(k.name).append(": ").append(num(k.stock)).append(" left, sells about ")
                        .append(num(k.perDay * 7)).append(" per week, order about ").append(num(k.suggestQty)).append('\n');
            }
        }
        if (!r.margins.isEmpty()) {
            sb.append("Low margin products:\n");
            for (int i = 0; i < r.margins.size() && i < 4; i++) {
                Margin k = r.margins.get(i);
                sb.append("- ").append(k.name).append(": margin ").append(Math.round(k.marginPct)).append("%")
                        .append(k.belowCost ? " (SOLD BELOW COST)" : "").append('\n');
            }
        }
        sb.append("Why numbers changed (this month so far vs same days last month):\n");
        for (String d : r.why.drivers) {
            sb.append("- ").append(d).append('\n');
        }
        return sb.toString();
    }

    public static String whyText(Why w) {
        StringBuilder sb = new StringBuilder();
        for (String d : w.drivers) {
            sb.append("• ").append(d).append('\n');
        }
        return sb.toString().trim();
    }

    // --------------------------------------------------------------- helpers

    private static void add(Map<String, Double> m, String k, double v) {
        Double cur = m.get(k);
        m.put(k, (cur == null ? 0 : cur) + v);
    }

    static double median(List<Double> v) {
        if (v.isEmpty()) {
            return 0;
        }
        List<Double> s = new ArrayList<>(v);
        Collections.sort(s);
        int n = s.size();
        return n % 2 == 1 ? s.get(n / 2) : (s.get(n / 2 - 1) + s.get(n / 2)) / 2.0;
    }

    private static String pct(double now, double prev) {
        if (prev <= 0) {
            return now > 0 ? "new" : "no change";
        }
        double p = (now - prev) / prev * 100.0;
        return String.format(Locale.US, "%+.0f%%", p);
    }

    public static String money(String cur, double v) {
        return String.format(Locale.US, "%s %,.0f", cur == null ? "" : cur, v);
    }

    private static String num(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.1f", v);
    }
}
