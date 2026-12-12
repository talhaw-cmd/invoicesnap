package com.talha.invoicesnap.insights;

import com.talha.invoicesnap.data.ItemPrice;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Rule-based "smart alerts". Pure Java so it can be unit tested. These are deterministic rules
 * (budget thresholds, spending pace, price changes), not machine learning.
 */
public final class InsightsEngine {

    public static class Input {
        public String monthTag = "";
        public String currency = "PKR";
        public int dayOfMonth = 1;
        public int daysInMonth = 30;
        public Map<String, String> categoryNames = new HashMap<>();
        /** Spend per category id in the current month so far. */
        public Map<String, Double> spentThisMonth = new HashMap<>();
        /** Spend per category id in each of the previous full months (up to 3 maps). */
        public List<Map<String, Double>> priorMonths = new ArrayList<>();
        /** Monthly limit per category id. */
        public Map<String, Double> budgets = new HashMap<>();
        /** Line-item prices, oldest first. */
        public List<ItemPrice> prices = new ArrayList<>();
    }

    private InsightsEngine() {
    }

    public static List<Insight> compute(Input in) {
        List<Insight> out = new ArrayList<>();
        budgetInsights(in, out);
        spikeInsights(in, out);
        priceInsights(in, out);
        Collections.sort(out, (a, b) -> Integer.compare(b.severity, a.severity));
        return out;
    }

    private static String name(Input in, String id) {
        String n = in.categoryNames.get(id);
        return n == null ? "Other" : n;
    }

    private static String money(Input in, double v) {
        return String.format(Locale.US, "%s %,.0f", in.currency, v);
    }

    private static void budgetInsights(Input in, List<Insight> out) {
        for (Map.Entry<String, Double> e : in.budgets.entrySet()) {
            double limit = e.getValue();
            if (limit <= 0) {
                continue;
            }
            String id = e.getKey();
            Double s = in.spentThisMonth.get(id);
            double spent = s == null ? 0 : s;
            double pct = spent / limit * 100.0;
            String cat = name(in, id);
            if (pct >= 100) {
                out.add(new Insight("budget100:" + in.monthTag + ":" + id, Insight.ALERT,
                        cat + " budget exceeded",
                        "You spent " + money(in, spent) + " of " + money(in, limit)
                                + " (" + Math.round(pct) + "%) this month."));
            } else if (pct >= 80) {
                out.add(new Insight("budget80:" + in.monthTag + ":" + id, Insight.WARNING,
                        cat + " budget almost used",
                        "You spent " + money(in, spent) + " of " + money(in, limit)
                                + " (" + Math.round(pct) + "%)."));
            } else if (in.dayOfMonth >= 7 && spent > 0) {
                double projected = spent / in.dayOfMonth * in.daysInMonth;
                if (projected > limit * 1.1) {
                    out.add(new Insight("pace:" + in.monthTag + ":" + id, Insight.WARNING,
                            cat + " may go over budget",
                            "At this pace you will spend about " + money(in, projected)
                                    + " this month, above your " + money(in, limit) + " limit."));
                }
            }
        }
    }

    private static void spikeInsights(Input in, List<Insight> out) {
        if (in.dayOfMonth < 5 || in.priorMonths.isEmpty()) {
            return;
        }
        double fraction = (double) in.dayOfMonth / in.daysInMonth;
        double avgTotal = 0;
        for (Map<String, Double> m : in.priorMonths) {
            for (double v : m.values()) {
                avgTotal += v;
            }
        }
        avgTotal /= in.priorMonths.size();
        for (Map.Entry<String, Double> e : in.spentThisMonth.entrySet()) {
            String id = e.getKey();
            double now = e.getValue();
            double avg = 0;
            for (Map<String, Double> m : in.priorMonths) {
                Double v = m.get(id);
                avg += v == null ? 0 : v;
            }
            avg /= in.priorMonths.size();
            if (avg <= 0) {
                continue;
            }
            double expected = avg * fraction;
            if (now > expected * 1.3 && (now - expected) >= avgTotal * 0.05) {
                out.add(new Insight("spike:" + in.monthTag + ":" + id, Insight.WARNING,
                        name(in, id) + " spending is higher than usual",
                        "So far " + money(in, now) + " this month; your usual by this day is about "
                                + money(in, expected) + "."));
            }
        }
    }

    private static void priceInsights(Input in, List<Insight> out) {
        // Latest vs previous purchase of the same item at the same vendor.
        Map<String, ItemPrice> last = new HashMap<>();
        List<Insight> found = new ArrayList<>();
        List<double[]> pct = new ArrayList<>();
        for (ItemPrice p : in.prices) {
            if (p.description == null || p.vendor == null) {
                continue;
            }
            String k = p.description.trim().toLowerCase(Locale.ROOT) + "|" + p.vendor.trim().toLowerCase(Locale.ROOT);
            ItemPrice prev = last.get(k);
            if (prev != null && prev.unitPrice > 0 && p.unitPrice >= prev.unitPrice * 1.15
                    && p.date > prev.date) {
                double rise = (p.unitPrice / prev.unitPrice - 1) * 100;
                found.removeIf(i -> i.key.equals("price:" + k));
                found.add(new Insight("price:" + k, Insight.INFO,
                        p.description.trim() + " got more expensive",
                        "At " + p.vendor.trim() + " it was " + money(in, prev.unitPrice) + " and is now "
                                + money(in, p.unitPrice) + " (+" + Math.round(rise) + "%)."));
            }
            last.put(k, p);
        }
        // Keep the three most recent findings.
        int from = Math.max(0, found.size() - 3);
        out.addAll(found.subList(from, found.size()));
    }
}
