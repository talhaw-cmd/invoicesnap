package com.talha.invoicesnap;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.talha.invoicesnap.ai.CategorySuggester;
import com.talha.invoicesnap.ai.ExtractionResult;
import com.talha.invoicesnap.ai.InvoiceParser;
import com.talha.invoicesnap.util.DateUtil;

import org.junit.Test;

public class InvoiceParserTest {

    private static final String GROCERY =
            "Imtiaz Super Market\nTel: 021-1234567\nINVOICE NO: INV-20418\nDate: 14/03/2025\n"
                    + "Milk Pack 1L 2 280.00 560.00\nBread 120.00\nRice 5kg 1,450.00\n"
                    + "Sub Total 2,130.00\nGST 17% 362.10\nGrand Total 2,492.10\nCash 3,000.00\nChange 507.90\n";

    @Test
    public void parsesGroceryReceipt() {
        ExtractionResult r = InvoiceParser.parse(GROCERY);
        assertEquals("Imtiaz Super Market", r.vendor);
        assertEquals("INV-20418", r.invoiceNo);
        assertEquals("2025-03-14", DateUtil.formatIso(r.dateMillis));
        assertEquals(2130.00, r.subtotal, 0.001);
        assertEquals(362.10, r.tax, 0.001);
        assertEquals(2492.10, r.total, 0.001);
        assertEquals(3, r.items.size());
        assertTrue(r.confidence > 0.9f);
    }

    @Test
    public void percentageIsNotTreatedAsTax() {
        ExtractionResult r = InvoiceParser.parse("Shop\nGST 17% 170.00\nTotal 1,170.00");
        assertEquals(170.00, r.tax, 0.001);
        assertEquals(1170.00, r.total, 0.001);
    }

    @Test
    public void totalOnNextLine() {
        ExtractionResult r = InvoiceParser.parse("SHELL PETROL PUMP\n5 Mar 2025\nTotal\n7,380.00\n");
        assertEquals(7380.00, r.total, 0.001);
    }

    @Test
    public void invalidDateIsRejected() {
        ExtractionResult r = InvoiceParser.parse("Ali Traders\nDate 31/02/2025\nTotal 100.00");
        assertNull(r.dateMillis);
    }

    @Test
    public void emptyTextGivesEmptyResult() {
        ExtractionResult r = InvoiceParser.parse("");
        assertNull(r.total);
        assertEquals(0f, r.confidence, 0.0001f);
    }

    @Test
    public void categorySuggestionUsesKeywords() {
        assertEquals("cat_transport", CategorySuggester.suggest("Shell Petrol Pump", ""));
        assertEquals("cat_health", CategorySuggester.suggest("Shifa Pharmacy", ""));
        assertNotNull(CategorySuggester.suggest(null, null));
    }
}
