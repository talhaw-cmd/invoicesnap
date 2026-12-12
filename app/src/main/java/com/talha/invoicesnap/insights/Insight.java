package com.talha.invoicesnap.insights;

/** One finding shown on the Home screen and, if new, sent as a notification. */
public class Insight {
    public static final int INFO = 0;
    public static final int WARNING = 1;
    public static final int ALERT = 2;

    /** Stable key (includes the month) so the same finding is notified only once. */
    public final String key;
    public final int severity;
    public final String title;
    public final String detail;

    public Insight(String key, int severity, String title, String detail) {
        this.key = key;
        this.severity = severity;
        this.title = title;
        this.detail = detail;
    }
}
