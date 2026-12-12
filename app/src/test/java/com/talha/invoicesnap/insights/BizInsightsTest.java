package com.talha.invoicesnap.insights;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class BizInsightsTest {

    private static final long DAY = 24L * 60 * 60 * 1000;
    private static final long TODAY = 1_800_000_000_000L;

    @Test
    public void lowStockWarnsAndOutOfStockAlerts() {
        List<BizInsights.Stock> s = new ArrayList<>();
        s.add(new BizInsights.Stock("a", "Rice", 3, 5));
        s.add(new BizInsights.Stock("b", "Oil", 0, 2));
        s.add(new BizInsights.Stock("c", "Salt", 50, 5));
        s.add(new BizInsights.Stock("d", "Tea", 1, 0));
        List<Insight> out = BizInsights.compute(s, new ArrayList<>(), TODAY, "2026-12", "PKR");
        assertEquals(2, out.size());
        assertEquals(Insight.WARNING, out.get(0).severity);
        assertEquals(Insight.ALERT, out.get(1).severity);
    }

    @Test
    public void overdueAndSoonDueAreSeparated() {
        List<BizInsights.Due> d = new ArrayList<>();
        d.add(new BizInsights.Due("1", "Ali", true, 500, TODAY - 2 * DAY));
        d.add(new BizInsights.Due("2", "Bilal", false, 700, TODAY + 2 * DAY));
        d.add(new BizInsights.Due("3", "Cara", true, 100, TODAY + 20 * DAY));
        d.add(new BizInsights.Due("4", "Dan", true, 0, TODAY - DAY));
        d.add(new BizInsights.Due("5", "Eve", true, 100, 0));
        List<Insight> out = BizInsights.compute(new ArrayList<>(), d, TODAY, "2026-12", "PKR");
        assertEquals(2, out.size());
        assertEquals(Insight.ALERT, out.get(0).severity);
        assertTrue(out.get(0).key.startsWith("overdue_"));
        assertTrue(out.get(1).key.startsWith("duesoon_"));
    }

    @Test
    public void lowStockKeyChangesEachMonthSoItCanNotifyAgain() {
        List<BizInsights.Stock> s = new ArrayList<>();
        s.add(new BizInsights.Stock("a", "Rice", 1, 5));
        String k1 = BizInsights.compute(s, new ArrayList<>(), TODAY, "2026-11", "PKR").get(0).key;
        String k2 = BizInsights.compute(s, new ArrayList<>(), TODAY, "2026-12", "PKR").get(0).key;
        assertTrue(!k1.equals(k2));
    }
}
