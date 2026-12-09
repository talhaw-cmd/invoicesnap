package com.talha.invoicesnap.util;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Locale;

/**
 * Writes plain text to a simple A4 PDF with wrapping and page breaks.
 * Lines ending in ":" with no lowercase letters before it are drawn as bold headings.
 */
public final class TextPdf {

    private static final int PAGE_W = 595;
    private static final int PAGE_H = 842;
    private static final int MARGIN = 40;

    private TextPdf() {
    }

    public static File write(Context context, String title, String subtitle, String body) throws IOException {
        Paint titleP = new Paint(Paint.ANTI_ALIAS_FLAG);
        titleP.setTextSize(20);
        titleP.setFakeBoldText(true);
        Paint sub = new Paint(Paint.ANTI_ALIAS_FLAG);
        sub.setTextSize(10);
        sub.setColor(0xFF666666);
        Paint head = new Paint(Paint.ANTI_ALIAS_FLAG);
        head.setTextSize(13);
        head.setFakeBoldText(true);
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setTextSize(11);
        float width = PAGE_W - 2f * MARGIN;

        PdfDocument doc = new PdfDocument();
        int pageNo = 1;
        PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create());
        Canvas c = page.getCanvas();
        float y = MARGIN + 14;
        c.drawText(title, MARGIN, y, titleP);
        y += 16;
        c.drawText(subtitle, MARGIN, y, sub);
        y += 26;
        for (String raw : body.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) {
                y += 6;
                continue;
            }
            boolean heading = isHeading(line);
            Paint p = heading ? head : text;
            if (heading) {
                y += 8;
            }
            int start = 0;
            while (start < line.length()) {
                int n = p.breakText(line, start, line.length(), true, width, null);
                if (n <= 0) {
                    n = 1;
                }
                int end = start + n;
                if (end < line.length()) {
                    int sp = line.lastIndexOf(' ', end);
                    if (sp > start) {
                        end = sp;
                    }
                }
                if (y > PAGE_H - MARGIN) {
                    doc.finishPage(page);
                    pageNo++;
                    page = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create());
                    c = page.getCanvas();
                    y = MARGIN + 14;
                }
                c.drawText(line.substring(start, end).trim(), MARGIN, y, p);
                y += heading ? 18 : 15;
                start = end;
                while (start < line.length() && line.charAt(start) == ' ') {
                    start++;
                }
            }
        }
        doc.finishPage(page);
        File dir = ExportUtil.exportsDir(context);
        File file = new File(dir, title.replaceAll("[^A-Za-z0-9]+", "_").toLowerCase(Locale.US) + "_"
                + DateUtil.formatIso(System.currentTimeMillis()) + ".pdf");
        try (OutputStream os = new FileOutputStream(file)) {
            doc.writeTo(os);
        } finally {
            doc.close();
        }
        return file;
    }

    private static boolean isHeading(String line) {
        if (!line.endsWith(":") || line.length() > 40) {
            return false;
        }
        return line.equals(line.toUpperCase(Locale.ROOT)) || !line.contains(" ");
    }
}
