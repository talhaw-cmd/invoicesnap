package com.talha.invoicesnap.ui.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Small grouped bar chart: two bars (sales, purchases) per month, drawn with Canvas. */
public class BarChartView extends View {

    private final List<String> labels = new ArrayList<>();
    private final List<Double> a = new ArrayList<>();
    private final List<Double> b = new ArrayList<>();
    private final Paint barA = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barB = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);

    public BarChartView(Context c) {
        this(c, null);
    }

    public BarChartView(Context c, @Nullable AttributeSet attrs) {
        super(c, attrs);
        barA.setColor(com.google.android.material.color.MaterialColors.getColor(c, com.google.android.material.R.attr.colorPrimary, 0xFF3B82F6));
        barB.setColor(com.google.android.material.color.MaterialColors.getColor(c, com.google.android.material.R.attr.colorSecondary, 0xFF2F2F31));
        text.setColor(com.google.android.material.color.MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurfaceVariant, 0xFF6B6B73));
        text.setTextSize(getResources().getDisplayMetrics().scaledDensity * 10);
        text.setTextAlign(Paint.Align.CENTER);
    }

    public void setData(List<String> labels, List<Double> first, List<Double> second) {
        this.labels.clear();
        this.labels.addAll(labels);
        a.clear();
        a.addAll(first);
        b.clear();
        b.addAll(second);
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int height = (int) (getResources().getDisplayMetrics().density * 160);
        setMeasuredDimension(resolveSize(getSuggestedMinimumWidth(), w), resolveSize(height, h));
    }

    @Override
    protected void onDraw(Canvas c) {
        int n = labels.size();
        if (n == 0) {
            return;
        }
        double max = 1;
        for (int i = 0; i < n; i++) {
            max = Math.max(max, Math.max(a.get(i), b.get(i)));
        }
        float w = getWidth();
        float labelH = text.getTextSize() + 8;
        float chartH = getHeight() - labelH - 4;
        float slot = w / n;
        float bar = slot / 3.2f;
        for (int i = 0; i < n; i++) {
            float x0 = i * slot + slot / 2f;
            float ha = (float) (a.get(i) / max * chartH);
            float hb = (float) (b.get(i) / max * chartH);
            float r = bar / 3f;
            c.drawRoundRect(x0 - bar - 1, chartH - Math.max(ha, 2), x0 - 1, chartH, r, r, barA);
            c.drawRoundRect(x0 + 1, chartH - Math.max(hb, 2), x0 + bar + 1, chartH, r, r, barB);
            String l = labels.get(i);
            c.drawText(l.length() > 3 ? l.substring(0, 3) : l, x0, getHeight() - 4, text);
        }
    }
}
