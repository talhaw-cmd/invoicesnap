package com.talha.invoicesnap.util;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Pure-Java date helpers (no Android dependency so they are unit-testable). */
public final class DateUtil {

    private DateUtil() {
    }

    public static String format(long millis) {
        return new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(new Date(millis));
    }

    public static String formatIso(long millis) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(millis));
    }

    /** Local noon of the given calendar day. Noon avoids time-zone/DST edge cases. */
    public static long noon(int year, int month1to12, int day) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month1to12 - 1, day, 12, 0, 0);
        return c.getTimeInMillis();
    }

    public static long today() {
        Calendar c = Calendar.getInstance();
        return noon(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    public static long startOfMonth() {
        Calendar c = Calendar.getInstance();
        return noon(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, 1) - 12L * 60 * 60 * 1000;
    }

    public static long endOfMonth() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH));
        return noon(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
                + 12L * 60 * 60 * 1000;
    }

    public static long startOfYear() {
        Calendar c = Calendar.getInstance();
        return noon(c.get(Calendar.YEAR), 1, 1) - 12L * 60 * 60 * 1000;
    }

    public static long daysAgo(int days) {
        return today() - days * 24L * 60 * 60 * 1000;
    }

    public static long farFuture() {
        return today() + 3650L * 24 * 60 * 60 * 1000;
    }

    /** MaterialDatePicker returns UTC midnight; convert to local noon of the same calendar day. */
    public static long fromPicker(long utcMillis) {
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.setTimeInMillis(utcMillis);
        return noon(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH) + 1, utc.get(Calendar.DAY_OF_MONTH));
    }

    public static long toPicker(long localMillis) {
        Calendar local = Calendar.getInstance();
        local.setTimeInMillis(localMillis);
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));
        return utc.getTimeInMillis();
    }

    public static boolean sameDay(long a, long b) {
        return formatIso(a).equals(formatIso(b));
    }

    /** [start, end] millis of the calendar month {@code monthsAgo} months back (0 = this month). */
    public static long[] monthBounds(int monthsAgo) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.add(Calendar.MONTH, -monthsAgo);
        int y = c.get(Calendar.YEAR);
        int m = c.get(Calendar.MONTH) + 1;
        long start = noon(y, m, 1) - 12L * 60 * 60 * 1000;
        long end = noon(y, m, c.getActualMaximum(Calendar.DAY_OF_MONTH)) + 12L * 60 * 60 * 1000;
        return new long[]{start, end};
    }

    /** "2026-12" style tag of the month {@code monthsAgo} months back. */
    public static String monthTag(int monthsAgo) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.add(Calendar.MONTH, -monthsAgo);
        return String.format(Locale.US, "%04d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1);
    }

    /** "Dec 2026" style label of the month {@code monthsAgo} months back. */
    public static String monthLabel(int monthsAgo) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.add(Calendar.MONTH, -monthsAgo);
        return new SimpleDateFormat("MMM yyyy", Locale.US).format(c.getTime());
    }

    public static int dayOfMonth() {
        return Calendar.getInstance().get(Calendar.DAY_OF_MONTH);
    }

    public static int daysInMonth() {
        return Calendar.getInstance().getActualMaximum(Calendar.DAY_OF_MONTH);
    }
}
