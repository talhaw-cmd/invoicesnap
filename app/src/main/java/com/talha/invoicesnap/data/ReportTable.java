package com.talha.invoicesnap.data;

import java.util.ArrayList;
import java.util.List;

/** A simple report: title, column headers and rows of text. Exported as CSV or PDF. */
public class ReportTable {
    public String title = "";
    public String subtitle = "";
    public final List<String> headers = new ArrayList<>();
    public final List<String[]> rows = new ArrayList<>();
}
