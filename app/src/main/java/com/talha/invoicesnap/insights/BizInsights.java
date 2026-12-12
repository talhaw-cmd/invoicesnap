package com.talha.invoicesnap.insights;

import com.talha.invoicesnap.util.MoneyUtil;

import java.util.ArrayList;
import java.util.List;

/** Pure rules for business alerts: low stock, overdue and soon-due payments. No Android classes. */
public final class BizInsights {

    public static class Stock {
        public String id;
        public String name;
        public double stock;
        public double reorderLevel;

        public Stock(String id, String name, double stock, double reorderLevel) {
            this.id = id;
            this.name = name;
            this.stock = stock;
            this.reorderLevel = reorderLevel;
        }
    }

    public static class Due {
        public String id;
        public String party;
        public boolean sales;
        public double outstanding;
        /** 0 = no due date. */
        public long dueDate;

        public Due(String id, String party, boolean sales, double outstanding, long dueDate) {
            this.id = id;
            this.party = party;
            this.sales = sales;
            this.outstanding = outstanding;
            this.dueDate = dueDate;
        }
    }

    private static final long DAY = 24L * 60 * 60 * 1000;

    private BizInsights() {
    }

    public static List<Insight> compute(List<Stock> stock, List<Due> dues, long today, String monthTag, String currency) {
        List<Insight> out = new ArrayList<>();
        for (Stock s : stock) {
            if (s.reorderLevel > 0 && s.stock <= s.reorderLevel) {
                boolean none = s.stock <= 0;
                out.add(new Insight("low_" + s.id + "_" + monthTag, none ? Insight.ALERT : Insight.WARNING,
                        none ? s.name + " is out of stock" : s.name + " is running low",
                        "Only " + trim(s.stock) + " left (reorder level " + trim(s.reorderLevel) + ")."));
            }
        }
        for (Due d : dues) {
            if (d.outstanding <= 0 || d.dueDate <= 0) {
                continue;
            }
            long days = (d.dueDate - today) / DAY;
            String who = d.party == null || d.party.isEmpty() ? (d.sales ? "a customer" : "a supplier") : d.party;
            String amt = MoneyUtil.format(d.outstanding, currency);
            if (d.dueDate < today) {
                long late = Math.max(1, (today - d.dueDate) / DAY);
                out.add(new Insight("overdue_" + d.id, Insight.ALERT,
                        d.sales ? "Payment overdue from " + who : "Your payment to " + who + " is overdue",
                        amt + " was due " + late + (late == 1 ? " day" : " days") + " ago."));
            } else if (days <= 3) {
                out.add(new Insight("duesoon_" + d.id, Insight.WARNING,
                        d.sales ? "Payment from " + who + " due soon" : "Payment to " + who + " due soon",
                        amt + (days == 0 ? " is due today." : " is due in " + days + (days == 1 ? " day." : " days."))));
            }
        }
        return out;
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
