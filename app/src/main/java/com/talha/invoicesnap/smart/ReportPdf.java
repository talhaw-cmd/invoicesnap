package com.talha.invoicesnap.smart;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import androidx.core.content.res.ResourcesCompat;

import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.BizStats;
import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.ExportUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The designed monthly report: dark header, four KPI cards, a sales vs expenses bar chart, an expense
 * donut, a cash forecast chart, a customers-to-chase table, and a second page with the written summary.
 * Drawn with Canvas so it needs no extra library. Colors and font match the app.
 */
public final class ReportPdf {

    private static final int W = 595;
    private static final int H = 842;
    private static final int M = 36;

    private static final int BG = 0xFFF6F6F7;
    private static final int CARD_STROKE = 0xFFE4E4E7;
    private static final int INK = 0xFF111113;
    private static final int MUTED = 0xFF6B6B73;
    private static final int BLUE = 0xFF3B82F6;
    private static final int DARK = 0xFF2F2F31;
    private static final int GREEN = 0xFF16A34A;
    private static final int RED = 0xFFD92D20;
    private static final int[] PALETTE = {0xFF3B82F6, 0xFF2F2F31, 0xFFF59E0B, 0xFF10B981, 0xFF8B5CF6, 0xFF9CA3AF};

    private final Context ctx;
    private final SmartLoader.Loaded data;
    private final BizStats stats;
    private final String cur;
    private final PdfDocument doc = new PdfDocument();
    private PdfDocument.Page page;
    private Canvas c;
    private int pageNo;
    private float y;

    private final Typeface regular;
    private final Typeface semi;
    private final Typeface bold;

    private ReportPdf(Context ctx, SmartLoader.Loaded data) {
        this.ctx = ctx;
        this.data = data;
        this.cur = data.input.currency;
        this.stats = BizStats.load(ctx, data.uid);
        Typeface r = ResourcesCompat.getFont(ctx, R.font.inter_regular);
        Typeface s = ResourcesCompat.getFont(ctx, R.font.inter_semibold);
        Typeface b = ResourcesCompat.getFont(ctx, R.font.inter_bold);
        regular = r == null ? Typeface.SANS_SERIF : r;
        semi = s == null ? Typeface.DEFAULT_BOLD : s;
        bold = b == null ? Typeface.DEFAULT_BOLD : b;
    }

    /** Blocking. {@code aiText} is the written summary from {@link BusinessReport#generate}. */
    public static File create(Context ctx, SmartLoader.Loaded data, String aiText) throws IOException {
        ReportPdf r = new ReportPdf(ctx, data);
        return r.build(aiText == null ? "" : aiText);
    }

    private File build(String aiText) throws IOException {
        try {
            newPage();
            header();
            kpis();
            salesExpenseChart(226, 176);
            float row2 = 226 + 176 + 14;
            donutCard(M, row2, 252, 168);
            forecastCard(M + 252 + 14, row2, W - 2 * M - 252 - 14, 168);
            risksTable(row2 + 168 + 14);

            newPage();
            y = M + 6;
            text("Summary", M, y + 14, paint(semi, 16, INK));
            y += 22;
            text("Written from your numbers. Figures come from rules; wording may come from Gemini.", M, y + 8,
                    paint(regular, 8.5f, MUTED));
            y += 22;
            summary(aiText);
            attention();
            footer();
            doc.finishPage(page);

            File file = new File(ExportUtil.exportsDir(ctx), "business_report_"
                    + DateUtil.formatIso(System.currentTimeMillis()) + ".pdf");
            try (OutputStream os = new FileOutputStream(file)) {
                doc.writeTo(os);
            }
            return file;
        } finally {
            doc.close();
        }
    }

    // ------------------------------------------------------------------ page

    private void newPage() {
        if (page != null) {
            footer();
            doc.finishPage(page);
        }
        pageNo++;
        page = doc.startPage(new PdfDocument.PageInfo.Builder(W, H, pageNo).create());
        c = page.getCanvas();
        c.drawColor(BG);
        y = M;
    }

    private void footer() {
        Paint p = paint(regular, 8, MUTED);
        c.drawText("InvoiceSnap  |  " + DateUtil.monthLabel(0), M, H - 22, p);
        String n = "Page " + pageNo;
        c.drawText(n, W - M - p.measureText(n), H - 22, p);
    }

    private void ensure(float need) {
        if (y + need > H - 48) {
            newPage();
            y = M;
        }
    }

    // ---------------------------------------------------------------- header

    private void header() {
        Paint bg = fill(INK);
        c.drawRect(0, 0, W, 104, bg);
        c.drawRect(M, 30, M + 28, 33, fill(BLUE));
        String biz = new PrefsManager(ctx).getBizName();
        text("Monthly business report", M, 62, paint(semi, 22, 0xFFFFFFFF));
        text(biz == null || biz.isEmpty() ? "InvoiceSnap" : biz, M, 82, paint(regular, 10.5f, 0xFFB5B5BD));
        Paint right = paint(regular, 9, 0xFFB5B5BD);
        String period = DateUtil.monthLabel(0) + " (so far)";
        String gen = "Generated " + DateUtil.format(System.currentTimeMillis());
        c.drawText(period, W - M - right.measureText(period), 62, right);
        c.drawText(gen, W - M - right.measureText(gen), 78, right);
    }

    // ------------------------------------------------------------------ KPIs

    private void kpis() {
        float gap = 10;
        float w = (W - 2 * M - 3 * gap) / 4f;
        float top = 126;
        kpi(M, top, w, "Sales", stats.salesMonth, delta(stats.salesMonth, stats.salesLastMonth, true));
        kpi(M + (w + gap), top, w, "Expenses", stats.purchasesMonth, delta(stats.purchasesMonth, stats.purchasesLastMonth, false));
        kpi(M + 2 * (w + gap), top, w, "Profit", stats.profitMonth(), delta(stats.profitMonth(), stats.profitLastMonth(), true));
        kpi(M + 3 * (w + gap), top, w, "Customers owe", stats.receivables,
                new String[]{stats.unpaidCount + " unpaid, " + stats.overdueCount + " overdue",
                        stats.overdueCount > 0 ? "R" : "N"});
    }

    private void kpi(float x, float top, float w, String label, double value, String[] delta) {
        card(x, top, w, 80);
        text(label, x + 12, top + 22, paint(regular, 8.5f, MUTED));
        text(compact(value), x + 12, top + 46, paint(bold, 16, INK));
        int col = "G".equals(delta[1]) ? GREEN : "R".equals(delta[1]) ? RED : MUTED;
        text(delta[0], x + 12, top + 66, paint(semi, 7.5f, col));
    }

    /** {text, G|R|N}: green when the change is good, red when bad. */
    private String[] delta(double now, double prev, boolean upIsGood) {
        if (prev == 0) {
            return new String[]{now == 0 ? "no data yet" : "new this month", "N"};
        }
        double p = (now - prev) / Math.abs(prev) * 100.0;
        boolean good = upIsGood ? p >= 0 : p <= 0;
        return new String[]{String.format(Locale.US, "%+.0f%% vs last month", p), good ? "G" : "R"};
    }

    // ---------------------------------------------------------------- charts

    private void salesExpenseChart(float top, float h) {
        float w = W - 2 * M;
        card(M, top, w, h);
        text("Sales vs expenses", M + 16, top + 26, paint(semi, 11, INK));
        text("Last 6 months", M + 16, top + 40, paint(regular, 8, MUTED));
        // legend
        legend(W - M - 150, top + 24, BLUE, "Sales");
        legend(W - M - 80, top + 24, DARK, "Expenses");

        List<String> labels = stats.monthLabels;
        List<Double> s = stats.monthSales;
        List<Double> e = stats.monthPurchases;
        int n = Math.min(labels.size(), Math.min(s.size(), e.size()));
        if (n == 0) {
            text("No data yet", M + 16, top + 90, paint(regular, 10, MUTED));
            return;
        }
        double max = 1;
        for (int i = 0; i < n; i++) {
            max = Math.max(max, Math.max(s.get(i), e.get(i)));
        }
        float left = M + 52;
        float right = W - M - 16;
        float plotTop = top + 56;
        float base = top + h - 28;
        Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
        grid.setColor(0xFFEEEEF0);
        grid.setStrokeWidth(0.8f);
        Paint axis = paint(regular, 7.5f, MUTED);
        for (int g = 0; g <= 3; g++) {
            float gy = base - (base - plotTop) * g / 3f;
            c.drawLine(left, gy, right, gy, grid);
            String t = compact(max * g / 3.0);
            c.drawText(t, left - 6 - axis.measureText(t), gy + 3, axis);
        }
        float groupW = (right - left) / n;
        float barW = Math.min(16, groupW / 3.2f);
        for (int i = 0; i < n; i++) {
            float cx = left + groupW * i + groupW / 2f;
            bar(cx - barW - 1.5f, base, barW, (float) (s.get(i) / max) * (base - plotTop), BLUE);
            bar(cx + 1.5f, base, barW, (float) (e.get(i) / max) * (base - plotTop), DARK);
            String lab = labels.get(i);
            c.drawText(lab, cx - axis.measureText(lab) / 2f, base + 14, axis);
        }
    }

    private void bar(float x, float base, float w, float h, int color) {
        if (h < 1) {
            h = 1;
        }
        c.drawRoundRect(new RectF(x, base - h, x + w, base + 3), 3, 3, fill(color));
        c.drawRect(new RectF(x, base, x + w, base + 3), fill(0xFFFFFFFF));
    }

    private void legend(float x, float yy, int color, String label) {
        c.drawCircle(x, yy - 3, 3.5f, fill(color));
        text(label, x + 8, yy, paint(regular, 8, MUTED));
    }

    private void donutCard(float x, float top, float w, float h) {
        card(x, top, w, h);
        text("Expenses by category", x + 16, top + 26, paint(semi, 11, INK));
        text(DateUtil.monthLabel(0), x + 16, top + 40, paint(regular, 8, MUTED));

        Map<String, Double> byCat = new HashMap<>();
        double total = 0;
        for (Analytics.Inv i : data.input.invoices) {
            if (!i.sales && i.date >= data.input.curFrom && i.date <= data.input.curTo) {
                String name = data.input.categoryNames.get(i.categoryId == null ? "cat_other" : i.categoryId);
                name = name == null ? "Other" : name;
                Double cur0 = byCat.get(name);
                byCat.put(name, (cur0 == null ? 0 : cur0) + i.total);
                total += i.total;
            }
        }
        if (total <= 0) {
            text("No expenses this month", x + 16, top + 100, paint(regular, 10, MUTED));
            return;
        }
        List<Map.Entry<String, Double>> list = new ArrayList<>(byCat.entrySet());
        java.util.Collections.sort(list, (a, b2) -> Double.compare(b2.getValue(), a.getValue()));
        List<String> names = new ArrayList<>();
        List<Double> vals = new ArrayList<>();
        double other = 0;
        for (int i = 0; i < list.size(); i++) {
            if (i < 5) {
                names.add(list.get(i).getKey());
                vals.add(list.get(i).getValue());
            } else {
                other += list.get(i).getValue();
            }
        }
        if (other > 0) {
            names.add("Other");
            vals.add(other);
        }
        float cx = x + 62;
        float cy = top + 108;
        float r = 40;
        Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(18);
        RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);
        float start = -90;
        for (int i = 0; i < vals.size(); i++) {
            float sweep = (float) (vals.get(i) / total * 360.0);
            arc.setColor(PALETTE[i % PALETTE.length]);
            c.drawArc(oval, start, Math.max(sweep - 1.5f, 0.5f), false, arc);
            start += sweep;
        }
        Paint centre = paint(bold, 10, INK);
        String t = compact(total);
        c.drawText(t, cx - centre.measureText(t) / 2f, cy + 4, centre);
        float lx = x + 124;
        float ly = top + 66;
        for (int i = 0; i < names.size() && i < 6; i++) {
            c.drawCircle(lx, ly - 3, 3.5f, fill(PALETTE[i % PALETTE.length]));
            String nm = names.get(i);
            if (nm.length() > 12) {
                nm = nm.substring(0, 11) + ".";
            }
            text(nm, lx + 8, ly, paint(regular, 8.5f, INK));
            text(String.format(Locale.US, "%.0f%%", vals.get(i) / total * 100.0), x + w - 16 - 24, ly, paint(semi, 8.5f, MUTED));
            ly += 17;
        }
    }

    private void forecastCard(float x, float top, float w, float h) {
        card(x, top, w, h);
        text("Cash forecast", x + 16, top + 26, paint(semi, 11, INK));
        text("Next 30 days, estimate", x + 16, top + 40, paint(regular, 8, MUTED));
        Analytics.Forecast f = data.result.f30;
        double max = Math.max(1, Math.max(f.in(), f.out()));
        float left = x + 16;
        float barMax = w - 32;
        hbar(left, top + 62, barMax, f.in() / max, GREEN, "Money in", f.in());
        hbar(left, top + 100, barMax, f.out() / max, RED, "Money out", f.out());
        String net = (f.net() >= 0 ? "Net +" : "Net -") + compact(Math.abs(f.net()));
        text(net, left, top + 148, paint(bold, 13, f.net() >= 0 ? GREEN : RED));
    }

    private void hbar(float x, float top, float maxW, double frac, int color, String label, double value) {
        text(label, x, top, paint(regular, 8.5f, MUTED));
        String v = compact(value);
        Paint vp = paint(semi, 8.5f, INK);
        c.drawText(v, x + maxW - vp.measureText(v), top, vp);
        c.drawRoundRect(new RectF(x, top + 6, x + maxW, top + 16), 5, 5, fill(0xFFEEEEF0));
        float bw = (float) Math.max(4, frac * maxW);
        c.drawRoundRect(new RectF(x, top + 6, x + bw, top + 16), 5, 5, fill(color));
    }

    // ----------------------------------------------------------------- table

    private void risksTable(float top) {
        float w = W - 2 * M;
        List<Analytics.Risk> risks = data.result.risks;
        int rows = Math.min(4, risks.size());
        float h = 58 + Math.max(1, rows) * 28;
        card(M, top, w, h);
        text("Customers to chase", M + 16, top + 26, paint(semi, 11, INK));
        text("Risk is scored from how late they paid before and what is overdue now", M + 16, top + 40,
                paint(regular, 8, MUTED));
        if (rows == 0) {
            text("Nobody to chase right now", M + 16, top + 66, paint(regular, 10, MUTED));
            return;
        }
        float ry = top + 62;
        Paint head = paint(semi, 7.5f, MUTED);
        c.drawText("CUSTOMER", M + 16, ry - 8, head);
        c.drawText("OWES", M + 250, ry - 8, head);
        c.drawText("AVG DAYS LATE", M + 330, ry - 8, head);
        c.drawText("RISK", W - M - 70, ry - 8, head);
        for (int i = 0; i < rows; i++) {
            Analytics.Risk k = risks.get(i);
            c.drawLine(M + 16, ry - 2, W - M - 16, ry - 2, fillLine(0xFFEEEEF0));
            String nm = k.name == null ? "" : k.name;
            if (nm.length() > 28) {
                nm = nm.substring(0, 27) + ".";
            }
            text(nm, M + 16, ry + 15, paint(semi, 9.5f, INK));
            text(compact(k.outstanding), M + 250, ry + 15, paint(regular, 9.5f, INK));
            text(String.valueOf(Math.round(k.avgDelayDays)), M + 330, ry + 15, paint(regular, 9.5f, INK));
            chip(W - M - 76, ry + 3, k.label + " " + k.score, k.score);
            ry += 28;
        }
    }

    private void chip(float x, float top, String label, int score) {
        int bg = score >= 60 ? 0xFFFEE4E2 : score >= 30 ? 0xFFFEF0C7 : 0xFFD1FADF;
        int fg = score >= 60 ? 0xFFB42318 : score >= 30 ? 0xFFB54708 : 0xFF027A48;
        c.drawRoundRect(new RectF(x, top, x + 60, top + 17), 8.5f, 8.5f, fill(bg));
        Paint p = paint(semi, 8, fg);
        c.drawText(label, x + 30 - p.measureText(label) / 2f, top + 12, p);
    }

    // ---------------------------------------------------------------- page 2

    private void summary(String body) {
        Paint headP = paint(semi, 10.5f, INK);
        Paint bodyP = paint(regular, 9.5f, 0xFF2F2F31);
        float width = W - 2 * M;
        for (String raw : body.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) {
                y += 4;
                continue;
            }
            boolean heading = line.endsWith(":") && line.length() < 40 && !line.startsWith("•");
            if (heading) {
                ensure(40);
                y += 10;
                c.drawRoundRect(new RectF(M, y - 9, M + 3, y + 3), 1.5f, 1.5f, fill(BLUE));
                c.drawText(titleCase(line.substring(0, line.length() - 1)), M + 10, y + 2, headP);
                y += 16;
                continue;
            }
            boolean bullet = line.startsWith("•") || line.startsWith("-");
            String t = bullet ? line.substring(1).trim() : line;
            float indent = bullet ? 14 : 0;
            if (bullet) {
                ensure(16);
                c.drawCircle(M + 4, y - 3, 1.8f, fill(BLUE));
            }
            y = wrap(t, M + indent, y, width - indent, bodyP, 13.5f);
        }
        y += 6;
    }

    private void attention() {
        Analytics.Result r = data.result;
        List<String> lines = new ArrayList<>();
        for (Analytics.Finding f : r.anomalies) {
            lines.add(f.title + ": " + f.detail);
        }
        for (Analytics.Reorder k : r.reorders) {
            lines.add("Reorder " + k.name + ": " + trimNum(k.stock) + " left, order about " + trimNum(k.suggestQty) + ".");
        }
        for (Analytics.Margin m : r.margins) {
            lines.add(m.name + ": margin " + Math.round(m.marginPct) + "%" + (m.belowCost ? ", sold below cost." : "."));
        }
        if (lines.isEmpty()) {
            return;
        }
        ensure(60);
        y += 12;
        c.drawRoundRect(new RectF(M, y - 9, M + 3, y + 3), 1.5f, 1.5f, fill(RED));
        c.drawText("Needs attention", M + 10, y + 2, paint(semi, 10.5f, INK));
        y += 18;
        Paint p = paint(regular, 9, 0xFF2F2F31);
        for (String l : lines) {
            ensure(30);
            c.drawCircle(M + 4, y - 3, 1.8f, fill(RED));
            y = wrap(l, M + 14, y, W - 2 * M - 14, p, 12.5f);
        }
    }

    // --------------------------------------------------------------- helpers

    private float wrap(String t, float x, float yy, float width, Paint p, float lineH) {
        String[] words = t.split(" ");
        StringBuilder line = new StringBuilder();
        for (String word : words) {
            String test = line.length() == 0 ? word : line + " " + word;
            if (p.measureText(test) > width && line.length() > 0) {
                ensure(lineH + 4);
                c.drawText(line.toString(), x, y, p);
                y += lineH;
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(test);
            }
        }
        if (line.length() > 0) {
            ensure(lineH + 4);
            c.drawText(line.toString(), x, y, p);
            y += lineH;
        }
        return y;
    }

    private void card(float x, float top, float w, float h) {
        RectF r = new RectF(x, top, x + w, top + h);
        c.drawRoundRect(r, 14, 14, fill(0xFFFFFFFF));
        Paint s = new Paint(Paint.ANTI_ALIAS_FLAG);
        s.setStyle(Paint.Style.STROKE);
        s.setStrokeWidth(0.8f);
        s.setColor(CARD_STROKE);
        c.drawRoundRect(r, 14, 14, s);
    }

    private void text(String t, float x, float yy, Paint p) {
        c.drawText(t, x, yy, p);
    }

    private Paint paint(Typeface tf, float size, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(tf);
        p.setTextSize(size);
        p.setColor(color);
        return p;
    }

    private Paint fill(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStyle(Paint.Style.FILL);
        return p;
    }

    private Paint fillLine(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStrokeWidth(0.8f);
        return p;
    }

    /** 1,234 -> 1.2K, 1,500,000 -> 1.5M, with the currency code in front. */
    private String compact(double v) {
        double a = Math.abs(v);
        String s;
        if (a >= 1_000_000) {
            s = String.format(Locale.US, "%.1fM", a / 1_000_000.0);
        } else if (a >= 10_000) {
            s = String.format(Locale.US, "%.1fK", a / 1_000.0);
        } else {
            s = String.format(Locale.US, "%,.0f", a);
        }
        return (v < 0 ? "-" : "") + cur + " " + s;
    }

    private static String titleCase(String upper) {
        String l = upper.toLowerCase(Locale.ROOT);
        return l.isEmpty() ? l : Character.toUpperCase(l.charAt(0)) + l.substring(1);
    }

    private static String trimNum(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.1f", v);
    }
}
