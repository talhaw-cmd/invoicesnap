package com.talha.invoicesnap.data;

/** Query result: a party with its invoice count, total business and outstanding balance. */
public class PartyStat {
    public String id;
    public String name;
    public String type;
    public String phone;
    public int invoiceCount;
    public double total;
    public double outstanding;
}
