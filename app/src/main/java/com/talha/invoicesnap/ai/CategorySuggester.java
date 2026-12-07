package com.talha.invoicesnap.ai;

import java.util.Locale;

/** Keyword-based category guess, used when the user has no history for a vendor yet. */
public final class CategorySuggester {

    private CategorySuggester() {
    }

    private static final String[][] RULES = {
            {"cat_food", "restaurant|cafe|coffee|pizza|burger|kfc|mcdonald|bbq|biryani|bakery|dhaba|karahi|hotel|food|kitchen|juice|ice cream|dine"},
            {"cat_groceries", "grocery|mart|supermarket|store|imtiaz|carrefour|metro|al-fatah|al fatah|naheed|hyperstar|vegetable|fruit|general store|kiryana"},
            {"cat_transport", "petrol|fuel|pso|shell|total parco|attock|careem|uber|indrive|taxi|parking|toll|motorway|cng|diesel"},
            {"cat_utilities", "electric|k-electric|k electric|lesco|iesco|wapda|sui|gas|ptcl|internet|nayatel|stormfiber|jazz|zong|telenor|ufone|water|bill|wasa"},
            {"cat_health", "pharmacy|chemist|medical|clinic|hospital|doctor|lab|diagnostic|dawai|medicine"},
            {"cat_office", "stationery|printing|print|software|subscription|hosting|domain|office|computer|laptop|cloud|adobe|google|microsoft"},
            {"cat_shopping", "daraz|shop|boutique|garments|clothing|shoes|electronics|mobile|gift|bazaar|mall|outfitters|khaadi|sapphire|bata"}
    };

    /** Returns a default category id, or "cat_other" when nothing matches. */
    public static String suggest(String vendor, String rawText) {
        String hay = ((vendor == null ? "" : vendor) + " "
                + (rawText == null ? "" : rawText.substring(0, Math.min(rawText.length(), 300))))
                .toLowerCase(Locale.ROOT);
        // Vendor name gets priority: check it alone first.
        String v = vendor == null ? "" : vendor.toLowerCase(Locale.ROOT);
        for (String[] rule : RULES) {
            if (matches(v, rule[1])) {
                return rule[0];
            }
        }
        for (String[] rule : RULES) {
            if (matches(hay, rule[1])) {
                return rule[0];
            }
        }
        return "cat_other";
    }

    private static boolean matches(String text, String keywords) {
        if (text.isEmpty()) {
            return false;
        }
        for (String k : keywords.split("\\|")) {
            if (text.contains(k)) {
                return true;
            }
        }
        return false;
    }
}
