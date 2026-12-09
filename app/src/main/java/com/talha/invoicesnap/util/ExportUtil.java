package com.talha.invoicesnap.util;

import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;

import androidx.core.content.FileProvider;

import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.ui.common.CategoryUi;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Builds CSV and PDF reports in the cache folder and shares them through FileProvider. */
public final class ExportUtil {

    private ExportUtil() {
    }

    public static File exportsDir(Context context) throws IOException {
        File dir = new File(context.getCacheDir(), "exports");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Cannot create exports folder");
        }
        return dir;
    }

    public static File writeCsv(Context context, List<Invoice> invoices, List<Category> categories) throws IOException {
        Map<String, Category> map = CategoryUi.byId(categories);
        File file = new File(exportsDir(context), "invoicesnap_" + DateUtil.formatIso(System.currentTimeMillis()) + ".csv");
        try (OutputStream os = new FileOutputStream(file);
             Writer w = new OutputStreamWriter(os, StandardCharsets.UTF_8)) {
            w.write('﻿'); // BOM so Excel opens UTF-8 correctly
            w.write("Date,Vendor,Invoice No,Category,Currency,Subtotal,Tax,Total,Source,Notes\n");
            for (Invoice i : invoices) {
                w.write(csv(DateUtil.formatIso(i.date)) + ",");
                w.write(csv(i.vendorName) + ",");
                w.write(csv(i.invoiceNo) + ",");
                w.write(csv(CategoryUi.name(map, i.categoryId)) + ",");
                w.write(csv(i.currency) + ",");
                w.write(MoneyUtil.plain(i.subtotal) + ",");
                w.write(MoneyUtil.plain(i.tax) + ",");
                w.write(MoneyUtil.plain(i.total) + ",");
                w.write(csv(i.extractionSource) + ",");
                w.write(csv(i.notes) + "\n");
            }
        }
        return file;
    }

    /** Quotes a CSV cell and neutralises spreadsheet formulas (a vendor named "=1+1" must stay text). */
    static String csv(String v) {
        if (v == null) {
            return "\"\"";
        }
        String s = v.replace("\r", " ").replace("\n", " ");
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) {
            s = "'" + s;
        }
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    public static File writePdf(Context context, List<Invoice> invoices, List<Category> categories,
                                String periodLabel, String currency) throws IOException {
        Map<String, Category> map = CategoryUi.byId(categories);
        final int pageW = 595;
        final int pageH = 842;
        final int margin = 40;

        Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
        title.setTextSize(20);
        title.setFakeBoldText(true);
        Paint head = new Paint(Paint.ANTI_ALIAS_FLAG);
        head.setTextSize(10);
        head.setFakeBoldText(true);
        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        body.setTextSize(10);
        Paint right = new Paint(body);
        right.setTextAlign(Paint.Align.RIGHT);
        Paint rightBold = new Paint(head);
        rightBold.setTextAlign(Paint.Align.RIGHT);
        Paint line = new Paint();
        line.setStrokeWidth(0.7f);
        line.setColor(0xFF999999);

        PdfDocument doc = new PdfDocument();
        int pageNo = 1;
        PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create());
        android.graphics.Canvas c = page.getCanvas();
        float y = margin + 10;

        c.drawText("InvoiceSnap report", margin, y, title);
        y += 18;
        c.drawText(periodLabel + "  |  generated " + DateUtil.format(System.currentTimeMillis()), margin, y, body);
        y += 24;

        double total = 0;
        for (Invoice i : invoices) {
            total += i.total;
        }

        y = header(c, y, margin, pageW, head, rightBold, line);
        for (Invoice i : invoices) {
            if (y > pageH - margin - 40) {
                doc.finishPage(page);
                pageNo++;
                page = doc.startPage(new PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create());
                c = page.getCanvas();
                y = margin + 10;
                y = header(c, y, margin, pageW, head, rightBold, line);
            }
            c.drawText(DateUtil.format(i.date), margin, y, body);
            c.drawText(cut(i.vendorName, 28), margin + 85, y, body);
            c.drawText(cut(CategoryUi.name(map, i.categoryId), 20), margin + 270, y, body);
            c.drawText(MoneyUtil.format(i.total, i.currency), pageW - margin, y, right);
            y += 16;
        }
        y += 6;
        c.drawLine(margin, y, pageW - margin, y, line);
        y += 18;
        c.drawText(invoices.size() + " invoices", margin, y, head);
        c.drawText("Total: " + MoneyUtil.format(total, currency), pageW - margin, y, rightBold);
        doc.finishPage(page);

        File file = new File(exportsDir(context), "invoicesnap_" + DateUtil.formatIso(System.currentTimeMillis()) + ".pdf");
        try (OutputStream os = new FileOutputStream(file)) {
            doc.writeTo(os);
        } finally {
            doc.close();
        }
        return file;
    }

    private static float header(android.graphics.Canvas c, float y, int margin, int pageW,
                                Paint head, Paint rightBold, Paint line) {
        c.drawText("Date", margin, y, head);
        c.drawText("Vendor", margin + 85, y, head);
        c.drawText("Category", margin + 270, y, head);
        c.drawText("Total", pageW - margin, y, rightBold);
        y += 6;
        c.drawLine(margin, y, pageW - margin, y, line);
        return y + 16;
    }


    /** CSV of a generic report table. */
    public static File writeTableCsv(Context context, com.talha.invoicesnap.data.ReportTable t) throws IOException {
        File file = new File(exportsDir(context), safeName(t.title) + "_" + DateUtil.formatIso(System.currentTimeMillis()) + ".csv");
        try (OutputStream os = new FileOutputStream(file);
             Writer w = new OutputStreamWriter(os, StandardCharsets.UTF_8)) {
            w.write('\ufeff');
            StringBuilder h = new StringBuilder();
            for (String s : t.headers) {
                h.append(h.length() > 0 ? "," : "").append(csv(s));
            }
            w.write(h + "\n");
            for (String[] row : t.rows) {
                StringBuilder r = new StringBuilder();
                for (int i = 0; i < row.length; i++) {
                    r.append(i > 0 ? "," : "").append(csv(row[i]));
                }
                w.write(r + "\n");
            }
        }
        return file;
    }

    /** PDF of a generic report table (columns share the page width; the first column is wider). */
    public static File writeTablePdf(Context context, com.talha.invoicesnap.data.ReportTable t) throws IOException {
        final int pageW = 595;
        final int pageH = 842;
        final int margin = 36;
        int cols = Math.max(1, t.headers.size());
        float usable = pageW - 2f * margin;
        float firstW = cols == 1 ? usable : usable * (cols <= 2 ? 0.65f : 0.28f);
        float otherW = cols == 1 ? 0 : (usable - firstW) / (cols - 1);

        Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
        title.setTextSize(18);
        title.setFakeBoldText(true);
        Paint head = new Paint(Paint.ANTI_ALIAS_FLAG);
        head.setTextSize(9);
        head.setFakeBoldText(true);
        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        body.setTextSize(9);
        Paint line = new Paint();
        line.setStrokeWidth(0.6f);
        line.setColor(0xFF999999);

        PdfDocument doc = new PdfDocument();
        int pageNo = 1;
        PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create());
        android.graphics.Canvas c = page.getCanvas();
        float y = margin + 10;
        c.drawText(t.title, margin, y, title);
        y += 16;
        c.drawText(t.subtitle + "  |  generated " + DateUtil.format(System.currentTimeMillis()), margin, y, body);
        y += 22;
        y = tableHeader(c, y, margin, firstW, otherW, t, head, line);
        for (String[] row : t.rows) {
            if (y > pageH - margin) {
                doc.finishPage(page);
                pageNo++;
                page = doc.startPage(new PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create());
                c = page.getCanvas();
                y = tableHeader(c, margin + 10, margin, firstW, otherW, t, head, line);
            }
            boolean strong = row.length > 0 && row[0] != null && (row[0].startsWith("TOTAL") || row[0].startsWith("PROFIT")
                    || row[0].startsWith("EXPENSES"));
            for (int i = 0; i < row.length && i < cols; i++) {
                float x = i == 0 ? margin : margin + firstW + (i - 1) * otherW;
                int max = i == 0 ? (int) (firstW / 4.6f) : (int) (otherW / 4.6f);
                c.drawText(cut(row[i], Math.max(4, max)), x, y, strong ? head : body);
            }
            y += 14;
        }
        doc.finishPage(page);
        File file = new File(exportsDir(context), safeName(t.title) + "_" + DateUtil.formatIso(System.currentTimeMillis()) + ".pdf");
        try (OutputStream os = new FileOutputStream(file)) {
            doc.writeTo(os);
        } finally {
            doc.close();
        }
        return file;
    }

    private static float tableHeader(android.graphics.Canvas c, float y, int margin, float firstW, float otherW,
                                     com.talha.invoicesnap.data.ReportTable t, Paint head, Paint line) {
        for (int i = 0; i < t.headers.size(); i++) {
            float x = i == 0 ? margin : margin + firstW + (i - 1) * otherW;
            c.drawText(t.headers.get(i), x, y, head);
        }
        y += 5;
        c.drawLine(margin, y, 595 - margin, y, line);
        return y + 14;
    }

    private static String safeName(String s) {
        return s.replaceAll("[^A-Za-z0-9]+", "_").toLowerCase(Locale.US);
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    public static void share(Context context, File file, String mime) {
        Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", file);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType(mime);
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        context.startActivity(Intent.createChooser(send, null));
    }

    public static String summaryText(Invoice i, String categoryName) {
        return String.format(Locale.US, "%s\nDate: %s\nCategory: %s\nTotal: %s%s",
                i.vendorName == null ? "Invoice" : i.vendorName,
                DateUtil.format(i.date), categoryName, MoneyUtil.format(i.total, i.currency),
                i.invoiceNo == null || i.invoiceNo.isEmpty() ? "" : "\nInvoice no: " + i.invoiceNo);
    }
}
