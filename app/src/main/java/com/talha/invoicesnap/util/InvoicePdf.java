package com.talha.invoicesnap.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;

import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.data.LineItem;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

/** Draws one invoice as a printable A4 PDF with the business header (name, logo, phone, address). */
public final class InvoicePdf {

    private static final int W = 595;
    private static final int H = 842;
    private static final int M = 40;

    private InvoicePdf() {
    }

    public static File create(Context context, Invoice inv, List<LineItem> items, String partyName) throws IOException {
        PrefsManager prefs = new PrefsManager(context);
        boolean sale = Invoice.TYPE_SALES.equals(inv.type);

        Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
        big.setTextSize(22);
        big.setFakeBoldText(true);
        Paint bold = new Paint(Paint.ANTI_ALIAS_FLAG);
        bold.setTextSize(11);
        bold.setFakeBoldText(true);
        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        body.setTextSize(11);
        Paint right = new Paint(body);
        right.setTextAlign(Paint.Align.RIGHT);
        Paint rightBold = new Paint(bold);
        rightBold.setTextAlign(Paint.Align.RIGHT);
        Paint line = new Paint();
        line.setStrokeWidth(0.7f);
        line.setColor(0xFF999999);

        PdfDocument doc = new PdfDocument();
        PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(W, H, 1).create());
        Canvas c = page.getCanvas();
        float y = M + 10;
        int pageNo = 1;

        String biz = prefs.getBizName().isEmpty() ? "InvoiceSnap" : prefs.getBizName();
        float textX = M;
        String logo = prefs.getBizLogo();
        if (!logo.isEmpty() && new File(logo).exists()) {
            try {
                Bitmap bmp = ImageUtil.decodeScaled(new File(logo), 120);
                c.drawBitmap(Bitmap.createScaledBitmap(bmp, 48, 48 * bmp.getHeight() / Math.max(1, bmp.getWidth()), true),
                        M, y - 14, null);
                textX = M + 60;
            } catch (Exception ignored) {
                // A bad logo file only means no logo on the PDF.
            }
        }
        c.drawText(biz, textX, y + 6, big);
        float ty = y + 22;
        if (!prefs.getBizPhone().isEmpty()) {
            c.drawText(prefs.getBizPhone(), textX, ty, body);
            ty += 14;
        }
        if (!prefs.getBizAddress().isEmpty()) {
            c.drawText(prefs.getBizAddress(), textX, ty, body);
            ty += 14;
        }
        c.drawText(sale ? "INVOICE" : "PURCHASE", W - M, y + 6, rightBold);
        c.drawText("Date: " + DateUtil.format(inv.date), W - M, y + 22, right);
        if (inv.invoiceNo != null && !inv.invoiceNo.isEmpty()) {
            c.drawText("No: " + inv.invoiceNo, W - M, y + 36, right);
        }
        y = Math.max(ty, y + 50) + 10;
        c.drawLine(M, y, W - M, y, line);
        y += 20;

        c.drawText(sale ? "Bill to:" : "Supplier:", M, y, bold);
        c.drawText(partyName == null || partyName.isEmpty() ? "-" : partyName, M + 60, y, body);
        y += 16;
        c.drawText("Status: " + inv.status + (inv.dueDate > 0 ? "   Due: " + DateUtil.format(inv.dueDate) : ""), M, y, body);
        y += 24;

        y = header(c, y, bold, rightBold, line);
        if (items != null) {
            for (LineItem li : items) {
                if (y > H - M - 120) {
                    doc.finishPage(page);
                    pageNo++;
                    page = doc.startPage(new PdfDocument.PageInfo.Builder(W, H, pageNo).create());
                    c = page.getCanvas();
                    y = header(c, M + 10, bold, rightBold, line);
                }
                c.drawText(cut(li.description, 40), M, y, body);
                c.drawText(trim(li.qty), M + 300, y, right);
                c.drawText(MoneyUtil.plain(li.unitPrice), M + 400, y, right);
                c.drawText(MoneyUtil.plain(li.amount), W - M, y, right);
                y += 16;
            }
        }
        y += 6;
        c.drawLine(M, y, W - M, y, line);
        y += 18;
        if (inv.subtotal > 0) {
            c.drawText("Subtotal", W - M - 120, y, body);
            c.drawText(MoneyUtil.plain(inv.subtotal), W - M, y, right);
            y += 16;
        }
        if (inv.tax > 0) {
            c.drawText(prefs.getTaxName(), W - M - 120, y, body);
            c.drawText(MoneyUtil.plain(inv.tax), W - M, y, right);
            y += 16;
        }
        c.drawText("Total (" + inv.currency + ")", W - M - 120, y, bold);
        c.drawText(MoneyUtil.plain(inv.total), W - M, y, rightBold);
        y += 16;
        if (inv.outstanding() > 0) {
            c.drawText("Balance due", W - M - 120, y, bold);
            c.drawText(MoneyUtil.plain(inv.outstanding()), W - M, y, rightBold);
        }
        doc.finishPage(page);

        File dir = new File(context.getCacheDir(), "exports");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Cannot create exports folder");
        }
        String no = inv.invoiceNo == null || inv.invoiceNo.isEmpty() ? DateUtil.formatIso(inv.date) : inv.invoiceNo;
        File file = new File(dir, "invoice_" + no.replaceAll("[^A-Za-z0-9._-]", "_") + ".pdf");
        try (OutputStream os = new FileOutputStream(file)) {
            doc.writeTo(os);
        } finally {
            doc.close();
        }
        return file;
    }

    private static float header(Canvas c, float y, Paint bold, Paint rightBold, Paint line) {
        c.drawText("Item", M, y, bold);
        c.drawText("Qty", M + 300, y, rightBold);
        c.drawText("Price", M + 400, y, rightBold);
        c.drawText("Amount", W - M, y, rightBold);
        y += 6;
        c.drawLine(M, y, W - M, y, line);
        return y + 16;
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
