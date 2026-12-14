package com.talha.invoicesnap.smart;

import android.content.Context;

import com.talha.invoicesnap.data.AppDatabase;
import com.talha.invoicesnap.data.Category;

import java.util.List;

/** Last-resort category guess by Gemini, used only when history and keywords found nothing. */
public final class SmartCategorizer {

    private SmartCategorizer() {
    }

    /** Blocking. Returns a valid category id, or null when Gemini is unavailable or unsure. */
    public static String ask(Context context, String vendor, List<String> items) {
        if (!AiText.available(context)) {
            return null;
        }
        try {
            List<Category> cats = AppDatabase.get(context).categoryDao().getAll();
            StringBuilder sb = new StringBuilder();
            for (Category c : cats) {
                sb.append(c.id).append(" = ").append(c.name).append('\n');
            }
            StringBuilder it = new StringBuilder();
            if (items != null) {
                for (int i = 0; i < items.size() && i < 8; i++) {
                    it.append(items.get(i)).append("; ");
                }
            }
            String answer = AiText.generate(context,
                    "Pick the best expense category for this receipt. Reply with ONLY the category id from the list, nothing else.\n"
                            + "Categories:\n" + sb + "Vendor: " + (vendor == null ? "" : vendor)
                            + "\nItems: " + it + "\nIf none fits, reply cat_other.");
            String id = answer.trim().split("\\s+")[0].replaceAll("[^A-Za-z0-9_\\-]", "");
            for (Category c : cats) {
                if (c.id.equals(id)) {
                    return id;
                }
            }
        } catch (Exception ignored) {
            // keep the keyword guess
        }
        return null;
    }
}
