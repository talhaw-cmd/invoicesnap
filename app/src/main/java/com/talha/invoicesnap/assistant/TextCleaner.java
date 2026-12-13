package com.talha.invoicesnap.assistant;

/** Turns the model's light markdown into plain text for a TextView. */
public final class TextCleaner {

    private TextCleaner() {
    }

    public static String plain(String s) {
        if (s == null) {
            return "";
        }
        String t = s.replace("**", "").replace("__", "").replace("`", "");
        StringBuilder out = new StringBuilder();
        for (String line : t.split("\\r?\\n")) {
            String l = line;
            String trimmed = l.trim();
            if (trimmed.startsWith("* ") || trimmed.startsWith("- ")) {
                l = "• " + trimmed.substring(2);
            } else if (trimmed.startsWith("#")) {
                l = trimmed.replaceFirst("^#+\\s*", "");
            }
            out.append(l).append('\n');
        }
        return out.toString().trim();
    }
}
