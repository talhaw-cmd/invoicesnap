package com.talha.invoicesnap.assistant;

import java.util.Locale;

/** Offline fallback: answers from the retrieved context without any model. Pure Java. */
public final class LocalAnswerer {

    /** Help chunk needs at least this score to be trusted as the answer. */
    public static final double HELP_MIN_SCORE = 4.0;

    private LocalAnswerer() {
    }

    public static String answer(ChatContext ctx) {
        if (!ctx.helpHits.isEmpty() && ctx.helpHits.get(0).score >= HELP_MIN_SCORE) {
            KnowledgeBase.Chunk c = ctx.helpHits.get(0).chunk;
            return c.title + "\n" + c.body;
        }
        if (!ctx.relatedLines.isEmpty()) {
            StringBuilder sb = new StringBuilder("Matching invoices:");
            for (String l : ctx.relatedLines) {
                sb.append("\n• ").append(l);
            }
            return sb.toString();
        }
        if (ctx.invoiceCount == 0) {
            return "You have no invoices yet. Scan your first receipt with the camera button.";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "This month: %s %,.2f", ctx.currency, ctx.thisMonth));
        sb.append(String.format(Locale.US, "\nLast month: %s %,.2f", ctx.currency, ctx.lastMonth));
        if (!ctx.topCategory.isEmpty()) {
            sb.append("\nTop category this month: ").append(ctx.topCategory);
        }
        sb.append("\nTotal invoices: ").append(ctx.invoiceCount);
        return sb.toString();
    }
}
