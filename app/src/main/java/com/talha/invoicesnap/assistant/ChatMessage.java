package com.talha.invoicesnap.assistant;

import java.util.ArrayList;
import java.util.List;

/** One bubble in the chat. */
public class ChatMessage {

    /** A tappable invoice shown under a bot answer. */
    public static class Source {
        public final String invoiceId;
        public final String label;

        public Source(String invoiceId, String label) {
            this.invoiceId = invoiceId;
            this.label = label;
        }
    }

    public final boolean fromUser;
    public final String text;
    public final List<Source> sources = new ArrayList<>();
    /** True when the answer came from the on-device fallback instead of Gemini. */
    public boolean offline;
    /** True for the first greeting bubble (it is not sent to the model as history). */
    public boolean welcome;
    /** Optional button under the bubble: {@link #ACTION_SALE} opens a draft invoice, {@link #ACTION_SHARE} shares text. */
    public String actionType;
    public String actionLabel;
    public String actionData;

    public static final String ACTION_SALE = "SALE";
    public static final String ACTION_SHARE = "SHARE";

    public ChatMessage(boolean fromUser, String text) {
        this.fromUser = fromUser;
        this.text = text;
    }
}
