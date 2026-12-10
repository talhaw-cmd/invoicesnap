package com.talha.invoicesnap;

import static org.junit.Assert.assertEquals;

import com.talha.invoicesnap.data.Invoice;
import org.junit.Test;

public class InvoiceOutstandingTest {

    private Invoice inv(String status, double total, double paid) {
        Invoice i = new Invoice();
        i.status = status;
        i.total = total;
        i.paidAmount = paid;
        return i;
    }

    @Test
    public void paidInvoiceHasNothingOutstanding() {
        assertEquals(0.0, inv(Invoice.STATUS_PAID, 1000, 0).outstanding(), 0.001);
    }

    @Test
    public void unpaidOwesWholeTotal() {
        assertEquals(1000.0, inv(Invoice.STATUS_UNPAID, 1000, 0).outstanding(), 0.001);
    }

    @Test
    public void partialOwesTheRest() {
        assertEquals(400.0, inv(Invoice.STATUS_PARTIAL, 1000, 600).outstanding(), 0.001);
    }
}
