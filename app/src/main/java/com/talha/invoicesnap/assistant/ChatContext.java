package com.talha.invoicesnap.assistant;

import com.talha.invoicesnap.data.Invoice;

import java.util.ArrayList;
import java.util.List;

/** Everything retrieved for one question: the text given to the model plus raw pieces for the fallback. */
public class ChatContext {
    public String text = "";
    public String currency = "PKR";
    public final List<Invoice> related = new ArrayList<>();
    public final List<String> relatedLines = new ArrayList<>();
    public final List<KnowledgeBase.Hit> helpHits = new ArrayList<>();
    public double thisMonth;
    public double lastMonth;
    public int invoiceCount;
    public String topCategory = "";
}
