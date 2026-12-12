package com.talha.invoicesnap.insights;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class InsightsEngineTest {

    private InsightsEngine.Input base() {
        InsightsEngine.Input in = new InsightsEngine.Input();
        in.monthTag = "2026-12";
        in.dayOfMonth = 10;
        in.daysInMonth = 31;
        in.categoryNames.put("f", "Food");
        return in;
    }

    @Test
    public void budgetExceededIsAlert() {
        InsightsEngine.Input in = base();
        in.budgets.put("f", 1000.0);
        in.spentThisMonth.put("f", 1200.0);
        List<Insight> out = InsightsEngine.compute(in);
        assertEquals(Insight.ALERT, out.get(0).severity);
    }

    @Test
    public void under80PercentAndSlowPaceGivesNothing() {
        InsightsEngine.Input in = base();
        in.budgets.put("f", 10000.0);
        in.spentThisMonth.put("f", 1000.0);
        assertTrue(InsightsEngine.compute(in).isEmpty());
    }
}
