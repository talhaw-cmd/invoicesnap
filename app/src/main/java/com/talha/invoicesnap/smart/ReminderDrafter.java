package com.talha.invoicesnap.smart;

import android.content.Context;

import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.util.Locale;

/** Writes a polite payment reminder for a customer: Gemini when available, a fixed template otherwise. */
public final class ReminderDrafter {

    public static final String EN = "en";
    public static final String ROMAN = "roman";
    public static final String URDU = "urdu";

    private static final long DAY = 24L * 60 * 60 * 1000;

    private ReminderDrafter() {
    }

    /** Facts about the reminder; nothing here is invented by the model. */
    public static class Facts {
        public String customer = "";
        public double amount;
        public String currency = "PKR";
        /** 0 when the invoice has no due date. */
        public long due;
        public String business = "";
        public String invoiceNo = "";
    }

    public static Facts facts(Context context, String customer, double amount, long due, String invoiceNo) {
        PrefsManager p = new PrefsManager(context);
        Facts f = new Facts();
        f.customer = customer == null ? "" : customer;
        f.amount = amount;
        f.currency = p.getCurrency();
        f.due = due;
        f.business = p.getBizName();
        f.invoiceNo = invoiceNo == null ? "" : invoiceNo;
        return f;
    }

    /** Blocking (may call Gemini). Never throws: falls back to the template. */
    public static String draft(Context context, Facts f, String lang) {
        if (AiText.available(context)) {
            try {
                String text = AiText.generate(context, prompt(f, lang, System.currentTimeMillis()));
                if (text != null && text.trim().length() > 20) {
                    return text.trim();
                }
            } catch (Exception ignored) {
                // use the template
            }
        }
        return template(f, lang, System.currentTimeMillis());
    }

    static String prompt(Facts f, String lang, long now) {
        String language = URDU.equals(lang) ? "Urdu (Urdu script)"
                : ROMAN.equals(lang) ? "Roman Urdu (Urdu written in English letters)" : "English";
        return "Write a short, polite payment reminder message (maximum 60 words) that a shopkeeper sends to a customer "
                + "on WhatsApp. Language: " + language + ". Plain text only, no markdown, no subject line, no placeholders.\n"
                + "Use ONLY these facts and do not invent anything:\n"
                + "Customer name: " + f.customer + "\n"
                + "Amount still unpaid: " + String.format(Locale.US, "%s %,.0f", f.currency, f.amount) + "\n"
                + dueLine(f, now)
                + (f.invoiceNo.isEmpty() ? "" : "Invoice number: " + f.invoiceNo + "\n")
                + (f.business.isEmpty() ? "" : "Sign the message with the business name: " + f.business + "\n")
                + "Tone: friendly and respectful, not threatening.";
    }

    private static String dueLine(Facts f, long now) {
        if (f.due <= 0) {
            return "";
        }
        if (f.due < now) {
            long days = Math.max(1, (now - f.due) / DAY);
            return "The payment is overdue by " + days + " days (due date " + DateUtil.format(f.due) + ").\n";
        }
        return "The payment is due on " + DateUtil.format(f.due) + ".\n";
    }

    static String template(Facts f, String lang, long now) {
        String amt = String.format(Locale.US, "%s %,.0f", f.currency, f.amount);
        String name = f.customer.isEmpty() ? "" : f.customer;
        String sign = f.business.isEmpty() ? "" : "\n- " + f.business;
        boolean overdue = f.due > 0 && f.due < now;
        long days = overdue ? Math.max(1, (now - f.due) / DAY) : 0;
        String inv = f.invoiceNo.isEmpty() ? "" : " (#" + f.invoiceNo + ")";
        if (URDU.equals(lang)) {
            return "السلام علیکم " + name + "،\nیاددہانی ہے کہ آپ کے ذمے " + amt + inv + " واجب الادا ہیں"
                    + (overdue ? " اور ادائیگی کی تاریخ کو " + days + " دن گزر چکے ہیں" : (f.due > 0 ? " (آخری تاریخ " + DateUtil.format(f.due) + ")" : ""))
                    + "۔ براہ کرم جلد ادائیگی کر دیں۔ شکریہ۔" + sign;
        }
        if (ROMAN.equals(lang)) {
            return "Assalam o Alaikum " + name + ",\nyeh ek chhoti si yaad dahani hai ke aap ki taraf " + amt + inv + " baqaya hain"
                    + (overdue ? " aur adaigi ki tareekh ko " + days + " din guzar chuke hain" : (f.due > 0 ? " (aakhri tareekh " + DateUtil.format(f.due) + ")" : ""))
                    + ". Meherbani karke jaldi ada kar dein. Shukriya." + sign;
        }
        return "Dear " + name + ",\nthis is a friendly reminder that " + amt + inv + " is still unpaid"
                + (overdue ? " and is overdue by " + days + (days == 1 ? " day" : " days") : (f.due > 0 ? " (due " + DateUtil.format(f.due) + ")" : ""))
                + ". Kindly arrange the payment at your earliest convenience. Thank you." + sign;
    }
}
