package com.talha.invoicesnap.util;

import android.content.Context;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;

import com.google.android.material.color.MaterialColors;

/** Small text helpers that keep numbers looking the same on every screen. */
public final class UiText {

    private UiText() {
    }

    /** Greys out the decimals of a formatted amount, like "PKR 4,950" followed by a soft ".00". */
    public static CharSequence amount(Context context, String formatted) {
        int dot = formatted.lastIndexOf('.');
        if (dot < 0) {
            return formatted;
        }
        int grey = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, 0xFF6B6B73);
        SpannableString s = new SpannableString(formatted);
        s.setSpan(new ForegroundColorSpan(grey), dot, formatted.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    public static int dp(Context context, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, context.getResources().getDisplayMetrics()));
    }
}
