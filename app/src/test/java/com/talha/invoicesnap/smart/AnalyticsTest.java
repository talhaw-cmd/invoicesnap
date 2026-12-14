package com.talha.invoicesnap.smart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AnalyticsTest {

    private static final long D = 86400000L;
    private static final long NOW = 1_800_000_000_000L;

    private static Analytics.Inv inv(String id, String pid, String party, boolean sales, long date, long due,
                                     double total, double out, String cat) {
        Analytics.Inv i = new Analytics.Inv();
        i.id = id;
        i.partyId = pid;
        i.party = party;
        i.sales = sales;
        i.date = date;
        i.due = due;
        i.total = total;
        i.outstanding = out;
        i.categoryId = cat;
        return i;
    }

    private static Analytics.Input base() {
        Analytics.Input in = new Analytics.Input();
        in.now = NOW;
        in.curFrom = NOW - 10 * D;
        in.curTo = NOW;
        in.prevFrom = NOW - 40 * D;
        in.prevTo = NOW - 30 * D;
        return in;
    }

    @Test
    public void lateCustomerGetsHighestRisk() {
        Analytics.Input in = base();
        in.invoices.add(inv("s1", "ali", "Ali", true, NOW - 50 * D, NOW - 40 * D, 1000, 0, null));
        Analytics.Pay p = new Analytics.Pay();
        p.invoiceId = "s1";
        p.date = NOW - 10 * D;
        p.amount = 1000;
        in.payments.add(p);
        in.invoices.add(inv("s2", "ali", "Ali", true, NOW - 30 * D, NOW - 20 * D, 2000, 2000, null));
        Analytics.Result r = Analytics.run(in);
        assertEquals("Ali", r.risks.get(0).name);
        assertEquals(1, r.risks.get(0).overdueCount);
        assertTrue(r.risks.get(0).avgDelayDays > 20);
    }

    @Test
    public void duplicateAndOutlierAreFlagged() {
        Analytics.Input in = base();
        for (int k = 0; k < 7; k++) {
            in.invoices.add(inv("f" + k, null, "Cafe" + k, false, NOW - (60 - k * 5) * D, 0, 500 + k * 10, 0, "cat_food"));
        }
        in.invoices.add(inv("big", null, "Fancy", false, NOW - 2 * D, 0, 5000, 0, "cat_food"));
        in.invoices.add(inv("d1", null, "Mart", false, NOW - 5 * D, 0, 800, 0, "cat_food"));
        in.invoices.add(inv("d2", null, "Mart", false, NOW - 4 * D, 0, 800, 0, "cat_food"));
        boolean dup = false;
        boolean big = false;
        for (Analytics.Finding f : Analytics.anomalies(in)) {
            dup |= f.title.contains("duplicate") && "d2".equals(f.ref);
            big |= f.title.contains("large") && "big".equals(f.ref);
        }
        assertTrue(dup);
        assertTrue(big);
    }

    @Test
    public void reorderAndBelowCost() {
        Analytics.Input in = base();
        Analytics.Prod p = new Analytics.Prod();
        p.id = "p1";
        p.name = "Soap";
        p.stock = 10;
        p.buy = 90;
        p.sell = 100;
        in.products.add(p);
        in.soldQty.put("p1", 120.0);
        Analytics.SaleLine l = new Analytics.SaleLine();
        l.productId = "p1";
        l.name = "Soap";
        l.qty = 10;
        l.amount = 850;
        l.date = NOW - D;
        in.saleLines.add(l);
        Analytics.Result r = Analytics.run(in);
        assertEquals(5.0, r.reorders.get(0).daysLeft, 1e-9);
        assertEquals(50.0, r.reorders.get(0).suggestQty, 1e-9);
        assertTrue(r.margins.get(0).belowCost);
    }
}
