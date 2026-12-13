package com.talha.invoicesnap.assistant;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/** Pure-Java text tokenizer for retrieval. Handles English and Roman Urdu filler words. */
public final class Tokenizer {

    private static final Set<String> STOP = new HashSet<>(Arrays.asList(
            // English
            "the", "and", "for", "are", "was", "were", "how", "what", "when", "where", "which", "who", "whom",
            "why", "can", "could", "should", "would", "does", "did", "has", "have", "had", "this", "that",
            "these", "those", "with", "from", "into", "about", "your", "you", "our", "its", "any", "all",
            "much", "many", "show", "tell", "give", "get", "last", "this", "total", "spent", "spend",
            "please", "app", "not", "but", "than", "then", "there", "their", "them", "mine", "own",
            // Roman Urdu
            "mujhe", "mujhay", "mujhy", "mera", "meri", "mere", "main", "mein", "hai", "hain", "hay", "hy",
            "hn", "kitna", "kitni", "kitne", "kya", "kyun", "kaise", "kaisay", "kese", "kab", "kahan",
            "kidhar", "kon", "kaun", "kis", "kay", "kai", "ka", "ki", "ko", "se", "say", "ne", "nay", "par",
            "per", "aur", "ya", "yeh", "yay", "woh", "wo", "ye", "kharcha", "kharch", "mahine", "mahina",
            "maheena", "baar", "bata", "batao", "bataen", "btao", "dikhao", "dikha", "karo", "kar", "karna",
            "karen", "kiya", "kia", "kiye", "hota", "hoti", "hota", "raha", "rahi", "rahay", "tha", "thi",
            "the", "abhi", "sab", "saari", "saray", "sara", "bohat", "buhut", "zyada", "kam", "wala", "wali",
            "wale", "liye", "lie", "ab", "tak", "hum", "tum", "aap", "unka", "uska", "iska", "isme", "usme"));

    private Tokenizer() {
    }

    /** Lower-cased, de-duplicated, stop-word-free tokens of length >= 3, in order of appearance. */
    public static LinkedHashSet<String> tokens(String text) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (text == null) {
            return out;
        }
        String[] parts = text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+");
        for (String p : parts) {
            if (p.length() < 3 || STOP.contains(p)) {
                continue;
            }
            String t = stem(p);
            if (t.length() >= 3 && !STOP.contains(t)) {
                out.add(t);
            }
        }
        return out;
    }

    /** Very small plural stripper: "invoices" -> "invoice", "categories" -> "category". */
    static String stem(String w) {
        if (w.length() > 4 && w.endsWith("ies")) {
            return w.substring(0, w.length() - 3) + "y";
        }
        if (w.length() > 4 && w.endsWith("es") && (w.endsWith("sses") || w.endsWith("xes") || w.endsWith("ches")
                || w.endsWith("shes"))) {
            return w.substring(0, w.length() - 2);
        }
        if (w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us")) {
            return w.substring(0, w.length() - 1);
        }
        return w;
    }
}
