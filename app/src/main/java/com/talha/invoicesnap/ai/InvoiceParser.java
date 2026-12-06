package com.talha.invoicesnap.ai;

import com.talha.invoicesnap.util.DateUtil;

import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rule-based extractor that turns raw OCR text into structured fields.
 * It is the offline fallback and also fills gaps in Gemini's answer.
 * Pure Java on purpose, so it can be unit tested without a phone.
 */
public final class InvoiceParser {

    private InvoiceParser() {
    }

    // A money-like number. Not part of a longer number, and never a percentage such as 17%.
    private static final Pattern AMOUNT =
            Pattern.compile("(?<![\\d,])(\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d{1,2})?(?![\\d,]|\\.\\d|\\s*%)");

    private static final Pattern INVOICE_NO = Pattern.compile(
            "\\b(?:invoice|inv|receipt|bill|order|ref|memo)\\s*(?:no|number|num|#|id)?\\.?\\s*[:#\\-]?\\s*([A-Z0-9][A-Z0-9\\-/]{2,})",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern DATE_DMY = Pattern.compile("(?<!\\d)(\\d{1,2})[/\\-.](\\d{1,2})[/\\-.](\\d{2,4})(?!\\d)");
    private static final Pattern DATE_YMD = Pattern.compile("(?<!\\d)(\\d{4})[/\\-.](\\d{1,2})[/\\-.](\\d{1,2})(?!\\d)");
    private static final String MONTHS = "jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec";
    private static final Pattern DATE_D_MON_Y = Pattern.compile(
            "(?<!\\d)(\\d{1,2})(?:st|nd|rd|th)?\\s*[-/ ]?\\s*(" + MONTHS + ")[a-z]*[,.\\-]?\\s*(\\d{2,4})(?!\\d)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DATE_MON_D_Y = Pattern.compile(
            "(" + MONTHS + ")[a-z]*\\.?\\s+(\\d{1,2})(?:st|nd|rd|th)?,?\\s+(\\d{4})(?!\\d)",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern ITEM_FULL = Pattern.compile(
            "^(.{2,40}?)\\s+(\\d+(?:\\.\\d+)?)\\s*[xX*]?\\s+(\\d[\\d,]*(?:\\.\\d{1,2})?)\\s+(\\d[\\d,]*(?:\\.\\d{1,2})?)\\s*$");
    private static final Pattern ITEM_SIMPLE = Pattern.compile(
            "^(.{2,40}?)\\s+(?:rs\\.?|pkr|\\$)?\\s*(\\d[\\d,]*\\.\\d{2})\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern NOT_ITEM = Pattern.compile(
            "total|tax|gst|vat|change|cash|balance|discount|amount|tender|paid|due|card|visa|round",
            Pattern.CASE_INSENSITIVE);

    public static ExtractionResult parse(String text) {
        ExtractionResult r = new ExtractionResult();
        r.rawText = text == null ? "" : text;
        r.source = "OCR";
        if (text == null || text.trim().isEmpty()) {
            return r;
        }
        String[] lines = text.split("\\r?\\n");

        r.vendor = findVendor(lines);
        r.invoiceNo = findInvoiceNo(text);
        r.dateMillis = findDate(lines);
        r.currency = findCurrency(text);
        findAmounts(lines, r);
        findItems(lines, r);
        r.computeConfidence();
        return r;
    }

    // ------------------------------------------------------------------ vendor

    static String findVendor(String[] lines) {
        int checked = 0;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) {
                continue;
            }
            if (++checked > 6) {
                break;
            }
            int letters = 0;
            int digits = 0;
            for (char c : line.toCharArray()) {
                if (Character.isLetter(c)) letters++;
                else if (Character.isDigit(c)) digits++;
            }
            if (letters < 3 || digits > letters) {
                continue;
            }
            String lower = line.toLowerCase(Locale.ROOT);
            if (lower.matches("^(tax\\s+|sales\\s+|cash\\s+)?(invoice|receipt|bill|memo|cash memo|customer copy|duplicate)\\b.*")) {
                continue;
            }
            if (lower.startsWith("date") || lower.startsWith("time") || lower.startsWith("tel")
                    || lower.startsWith("phone") || lower.startsWith("ntn") || lower.startsWith("strn")
                    || lower.startsWith("www") || lower.contains("@")) {
                continue;
            }
            String cleaned = line.replaceAll("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}.)]+$", "").trim();
            if (cleaned.length() > 60) {
                cleaned = cleaned.substring(0, 60).trim();
            }
            if (cleaned.length() >= 3) {
                return cleaned;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ invoice number

    static String findInvoiceNo(String text) {
        Matcher m = INVOICE_NO.matcher(text);
        while (m.find()) {
            String g = m.group(1);
            boolean hasDigit = false;
            for (char c : g.toCharArray()) {
                if (Character.isDigit(c)) {
                    hasDigit = true;
                    break;
                }
            }
            if (hasDigit) {
                return g;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ date

    static Long findDate(String[] lines) {
        // Lines that mention "date" first, then everything else.
        for (int pass = 0; pass < 2; pass++) {
            for (String line : lines) {
                boolean hasWord = line.toLowerCase(Locale.ROOT).contains("date");
                if ((pass == 0) != hasWord) {
                    continue;
                }
                Long d = dateInLine(line);
                if (d != null) {
                    return d;
                }
            }
        }
        return null;
    }

    private static Long dateInLine(String line) {
        Matcher m = DATE_YMD.matcher(line);
        while (m.find()) {
            Long d = build(toInt(m.group(1)), toInt(m.group(2)), toInt(m.group(3)));
            if (d != null) return d;
        }
        m = DATE_DMY.matcher(line);
        while (m.find()) {
            int a = toInt(m.group(1));
            int b = toInt(m.group(2));
            int y = fixYear(toInt(m.group(3)));
            // Pakistan and most of the world write day/month/year.
            Long d = build(y, b, a);
            if (d == null) {
                d = build(y, a, b);
            }
            if (d != null) return d;
        }
        m = DATE_D_MON_Y.matcher(line);
        while (m.find()) {
            Long d = build(fixYear(toInt(m.group(3))), monthNumber(m.group(2)), toInt(m.group(1)));
            if (d != null) return d;
        }
        m = DATE_MON_D_Y.matcher(line);
        while (m.find()) {
            Long d = build(toInt(m.group(3)), monthNumber(m.group(1)), toInt(m.group(2)));
            if (d != null) return d;
        }
        return null;
    }

    private static int toInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static int fixYear(int y) {
        return y < 100 && y >= 0 ? 2000 + y : y;
    }

    private static int monthNumber(String name) {
        String[] m = MONTHS.split("\\|");
        String n = name.toLowerCase(Locale.ROOT).substring(0, 3);
        for (int i = 0; i < m.length; i++) {
            if (m[i].equals(n)) return i + 1;
        }
        return -1;
    }

    private static Long build(int year, int month, int day) {
        if (year < 2000 || year > 2100 || month < 1 || month > 12 || day < 1 || day > 31) {
            return null;
        }
        Calendar c = Calendar.getInstance();
        c.setLenient(false);
        c.clear();
        try {
            c.set(year, month - 1, day, 12, 0, 0);
            c.getTimeInMillis(); // throws when the day does not exist (e.g. 31 Feb)
        } catch (IllegalArgumentException e) {
            return null;
        }
        return DateUtil.noon(year, month, day);
    }

    // ------------------------------------------------------------------ currency

    static String findCurrency(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        if (t.contains("pkr") || t.matches("(?s).*\\brs\\b.*") || t.contains("rs.") || t.contains("rupee")) return "PKR";
        if (t.contains("usd") || t.contains("$")) return "USD";
        if (t.contains("eur") || t.contains("€")) return "EUR";
        if (t.contains("gbp") || t.contains("£")) return "GBP";
        if (t.contains("aed") || t.contains("dirham")) return "AED";
        if (t.contains("sar") || t.contains("riyal")) return "SAR";
        return null;
    }

    // ------------------------------------------------------------------ amounts

    private static Double lastAmount(String line) {
        Matcher m = AMOUNT.matcher(line);
        Double last = null;
        while (m.find()) {
            try {
                last = Double.parseDouble(m.group().replace(",", ""));
            } catch (NumberFormatException ignored) {
                // keep previous value
            }
        }
        return last;
    }

    private static boolean numericOnly(String line) {
        String t = line.replaceAll("(?i)rs\\.?|pkr|usd|eur|gbp|aed|sar|[\\$€£:\\s]", "");
        return !t.isEmpty() && t.matches("[\\d,]+(\\.\\d{1,2})?");
    }

    private static void findAmounts(String[] lines, ExtractionResult r) {
        Double grand = null;
        Double total = null;
        Double sub = null;
        Double tax = null;
        double maxAmount = 0;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String lower = line.toLowerCase(Locale.ROOT);
            Double v = lastAmount(line);
            if (v == null && i + 1 < lines.length && numericOnly(lines[i + 1])) {
                v = lastAmount(lines[i + 1]);
            }
            if (v == null) {
                continue;
            }
            if (lower.contains(".") && v > maxAmount && !lower.contains("tel") && !lower.contains("phone")) {
                maxAmount = Math.max(maxAmount, v);
            }

            if (lower.matches(".*sub\\s*-?\\s*total.*")) {
                if (sub == null) sub = v;
            } else if (lower.contains("total") && (lower.contains("incl") || lower.contains("inclusive"))) {
                total = v;
            } else if (lower.matches(".*\\b(gst|vat|sales tax|tax|fbr|s\\.?\\s?tax)\\b.*")
                    && !lower.contains("invoice") && !lower.contains("receipt") && !lower.contains("total")
                    && !lower.contains("ntn") && !lower.contains("strn")) {
                if (tax == null) tax = v;
            } else if (lower.matches(".*(grand\\s*total|net\\s*total|net\\s*amount|total\\s*amount|amount\\s*due|balance\\s*due|total\\s*payable|amount\\s*payable|total\\s*due|payable).*")) {
                grand = v;
            } else if (lower.contains("total")) {
                total = v;
            }
        }

        if (grand != null) {
            r.total = grand;
        } else if (total != null) {
            r.total = total;
        } else if (sub != null && tax != null) {
            r.total = sub + tax;
        } else if (maxAmount > 0) {
            r.total = maxAmount;
        }
        r.subtotal = sub;
        if (tax != null && (r.total == null || tax < r.total)) {
            r.tax = tax;
        }
        if (r.subtotal != null && r.total != null && r.subtotal > r.total) {
            r.subtotal = null;
        }
        // If we have total and tax but no subtotal, derive it so the numbers add up.
        if (r.subtotal == null && r.total != null && r.tax != null) {
            r.subtotal = Math.round((r.total - r.tax) * 100.0) / 100.0;
        }
    }

    // ------------------------------------------------------------------ items

    private static void findItems(String[] lines, ExtractionResult r) {
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty() || r.items.size() >= 30) {
                continue;
            }
            Matcher full = ITEM_FULL.matcher(line);
            if (full.matches() && !NOT_ITEM.matcher(full.group(1)).find() && hasLetters(full.group(1))) {
                double qty = num(full.group(2));
                double price = num(full.group(3));
                double amount = num(full.group(4));
                if (qty > 0 && Math.abs(qty * price - amount) <= Math.max(1.0, amount * 0.02)) {
                    ExtractionResult.Item it = new ExtractionResult.Item();
                    it.description = full.group(1).trim();
                    it.qty = qty;
                    it.unitPrice = price;
                    it.amount = amount;
                    r.items.add(it);
                    continue;
                }
            }
            Matcher simple = ITEM_SIMPLE.matcher(line);
            if (simple.matches() && !NOT_ITEM.matcher(simple.group(1)).find() && hasLetters(simple.group(1))) {
                ExtractionResult.Item it = new ExtractionResult.Item();
                it.description = simple.group(1).trim();
                it.qty = 1;
                it.amount = num(simple.group(2));
                it.unitPrice = it.amount;
                r.items.add(it);
            }
        }
    }

    private static boolean hasLetters(String s) {
        int n = 0;
        for (char c : s.toCharArray()) {
            if (Character.isLetter(c)) n++;
        }
        return n >= 2;
    }

    private static double num(String s) {
        return Double.parseDouble(s.replace(",", ""));
    }
}
