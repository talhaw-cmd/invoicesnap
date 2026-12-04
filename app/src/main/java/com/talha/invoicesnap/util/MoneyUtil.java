package com.talha.invoicesnap.util;

import java.util.Locale;

public final class MoneyUtil {

    private MoneyUtil() {
    }

    public static String format(double value, String currency) {
        return String.format(Locale.US, "%s %,.2f", currency == null ? "" : currency, value);
    }

    public static String plain(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    /** Parses user input such as "1,250.50"; returns 0 for blank or invalid text. */
    public static double parse(String text) {
        if (text == null) {
            return 0;
        }
        String t = text.trim().replace(",", "");
        if (t.isEmpty()) {
            return 0;
        }
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
