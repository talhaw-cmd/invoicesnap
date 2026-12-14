package com.talha.invoicesnap.smart;

import android.content.Context;

import com.talha.invoicesnap.assistant.GeminiText;
import com.talha.invoicesnap.assistant.TextCleaner;
import com.talha.invoicesnap.util.NetworkUtil;
import com.talha.invoicesnap.util.PrefsManager;

/** Small helper so every AI feature asks Gemini the same way and can fall back when it cannot. */
public final class AiText {

    private AiText() {
    }

    /** True when the Gemini switch is on and the phone is online. */
    public static boolean available(Context context) {
        return new PrefsManager(context).isUseGemini() && NetworkUtil.isOnline(context);
    }

    /** Blocking. Throws when Gemini is unavailable or fails: callers catch and use their local fallback. */
    public static String generate(Context context, String prompt) throws Exception {
        if (!available(context)) {
            throw new IllegalStateException("Gemini is off or the phone is offline");
        }
        return TextCleaner.plain(new GeminiText().generate(prompt));
    }

    /** First JSON object found in a model answer (tolerates ``` fences), or null. */
    public static String jsonObject(String text) {
        if (text == null) {
            return null;
        }
        int s = text.indexOf('{');
        int e = text.lastIndexOf('}');
        return s >= 0 && e > s ? text.substring(s, e + 1) : null;
    }
}
