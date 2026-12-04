package com.talha.invoicesnap.util;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

public class PrefsManager {

    private static final String FILE = "invoicesnap_prefs";
    private static final String K_ONBOARDING = "onboarding_done";
    private static final String K_THEME = "theme_mode";
    private static final String K_CURRENCY = "currency";
    private static final String K_GEMINI = "use_gemini";
    private static final String K_VOICE_LANG = "voice_lang";
    private static final String K_ALERTS = "smart_alerts";
    private static final String K_NOTIF_ASKED = "notif_perm_asked";
    private static final String K_NOTIFIED = "notified_keys";
    private static final String K_BACKFILL = "suppliers_backfilled";
    private static final String K_BIZ_NAME = "biz_name";
    private static final String K_BIZ_PHONE = "biz_phone";
    private static final String K_BIZ_ADDRESS = "biz_address";
    private static final String K_BIZ_LOGO = "biz_logo";
    private static final String K_TAX_NAME = "tax_name";
    private static final String K_TAX_RATE = "tax_rate";

    public static final String[] CURRENCIES = {"PKR", "USD", "EUR", "GBP", "AED", "SAR", "INR"};

    private final SharedPreferences sp;

    public PrefsManager(Context context) {
        sp = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public boolean isOnboardingDone() {
        return sp.getBoolean(K_ONBOARDING, false);
    }

    public void setOnboardingDone(boolean done) {
        sp.edit().putBoolean(K_ONBOARDING, done).apply();
    }

    public int getThemeMode() {
        return sp.getInt(K_THEME, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    public void setThemeMode(int mode) {
        sp.edit().putInt(K_THEME, mode).apply();
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    public String getCurrency() {
        return sp.getString(K_CURRENCY, "PKR");
    }

    public void setCurrency(String currency) {
        sp.edit().putString(K_CURRENCY, currency).apply();
    }

    public boolean isUseGemini() {
        return sp.getBoolean(K_GEMINI, true);
    }

    public void setUseGemini(boolean use) {
        sp.edit().putBoolean(K_GEMINI, use).apply();
    }


    /** Speech-recognition language: "ur-PK" (Urdu) or "en-US". */
    public String getVoiceLang() {
        return sp.getString(K_VOICE_LANG, "ur-PK");
    }

    public void setVoiceLang(String lang) {
        sp.edit().putString(K_VOICE_LANG, lang).apply();
    }

    public boolean isSmartAlerts() {
        return sp.getBoolean(K_ALERTS, true);
    }

    public void setSmartAlerts(boolean on) {
        sp.edit().putBoolean(K_ALERTS, on).apply();
    }

    public boolean isNotifPermAsked() {
        return sp.getBoolean(K_NOTIF_ASKED, false);
    }

    public void setNotifPermAsked(boolean asked) {
        sp.edit().putBoolean(K_NOTIF_ASKED, asked).apply();
    }

    public boolean wasNotified(String key) {
        return sp.getStringSet(K_NOTIFIED, new java.util.HashSet<>()).contains(key);
    }

    public void markNotified(String key) {
        // The set returned by getStringSet must not be modified, so copy it first.
        java.util.Set<String> copy = new java.util.HashSet<>(sp.getStringSet(K_NOTIFIED, new java.util.HashSet<>()));
        copy.add(key);
        if (copy.size() > 200) {
            java.util.List<String> sorted = new java.util.ArrayList<>(copy);
            java.util.Collections.sort(sorted);
            copy = new java.util.HashSet<>(sorted.subList(sorted.size() - 100, sorted.size()));
            copy.add(key);
        }
        sp.edit().putStringSet(K_NOTIFIED, copy).apply();
    }

    public boolean isSuppliersBackfilled() {
        return sp.getBoolean(K_BACKFILL, false);
    }

    public void setSuppliersBackfilled(boolean done) {
        sp.edit().putBoolean(K_BACKFILL, done).apply();
    }

    public String getBizName() {
        return sp.getString(K_BIZ_NAME, "");
    }

    public String getBizPhone() {
        return sp.getString(K_BIZ_PHONE, "");
    }

    public String getBizAddress() {
        return sp.getString(K_BIZ_ADDRESS, "");
    }

    /** Absolute path of the business logo image, or "". */
    public String getBizLogo() {
        return sp.getString(K_BIZ_LOGO, "");
    }

    public String getTaxName() {
        return sp.getString(K_TAX_NAME, "Tax");
    }

    /** Default tax percentage for new sales invoices (0 = none). */
    public float getTaxRate() {
        return sp.getFloat(K_TAX_RATE, 0f);
    }

    public void setBusiness(String name, String phone, String address, String taxName, float taxRate) {
        sp.edit().putString(K_BIZ_NAME, name).putString(K_BIZ_PHONE, phone).putString(K_BIZ_ADDRESS, address)
                .putString(K_TAX_NAME, taxName).putFloat(K_TAX_RATE, taxRate).apply();
    }

    public void setBizLogo(String path) {
        sp.edit().putString(K_BIZ_LOGO, path == null ? "" : path).apply();
    }

    public void applyTheme() {
        AppCompatDelegate.setDefaultNightMode(getThemeMode());
    }
}
