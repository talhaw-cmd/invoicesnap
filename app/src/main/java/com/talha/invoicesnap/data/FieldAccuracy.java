package com.talha.invoicesnap.data;

/** Query result: how often the AI got a field right, per extraction source. */
public class FieldAccuracy {
    public String field;
    public String source;
    public int total;
    public int correctCount;
}
