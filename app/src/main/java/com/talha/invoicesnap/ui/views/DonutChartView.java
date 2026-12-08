package com.talha.invoicesnap.ui.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;

import java.util.List;

/** Simple donut chart drawn with Canvas (no third-party chart library needed). */
public class DonutChartView extends View {

    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint topPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bottomPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private float[] values = new float[0];
    private int[] colors = new int[0];
    private String centerTop = "";
    private String centerBottom = "";

    public DonutChartView(Context context) {
        this(context, null);
    }

    public DonutChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeCap(Paint.Cap.BUTT);
        topPaint.setTextAlign(Paint.Align.CENTER);
        topPaint.setFakeBoldText(true);
        topPaint.setTextSize(sp(15));
        bottomPaint.setTextAlign(Paint.Align.CENTER);
        bottomPaint.setTextSize(sp(11));
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
    }

    public void setData(List<Float> v, List<Integer> c) {
        values = new float[v.size()];
        colors = new int[v.size()];
        for (int i = 0; i < v.size(); i++) {
            values[i] = Math.max(0f, v.get(i));
            colors[i] = c.get(i);
        }
        invalidate();
    }

    public void setCenterText(String top, String bottom) {
        centerTop = top == null ? "" : top;
        centerBottom = bottom == null ? "" : bottom;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float size = Math.min(getWidth(), getHeight());
        float stroke = size * 0.16f;
        arcPaint.setStrokeWidth(stroke);
        float pad = stroke / 2f + 2f;
        float left = (getWidth() - size) / 2f + pad;
        float top = (getHeight() - size) / 2f + pad;
        rect.set(left, top, left + size - 2 * pad, top + size - 2 * pad);

        float sum = 0;
        for (float v : values) {
            sum += v;
        }
        if (sum <= 0) {
            arcPaint.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutline));
            canvas.drawArc(rect, 0, 360, false, arcPaint);
        } else {
            float start = -90f;
            float gap = values.length > 1 ? 2f : 0f;
            for (int i = 0; i < values.length; i++) {
                float sweep = values[i] / sum * 360f;
                if (sweep <= 0) {
                    continue;
                }
                arcPaint.setColor(colors[i]);
                canvas.drawArc(rect, start, Math.max(0.5f, sweep - gap), false, arcPaint);
                start += sweep;
            }
        }

        topPaint.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface));
        bottomPaint.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant));
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        canvas.drawText(centerTop, cx, cy + sp(2), topPaint);
        canvas.drawText(centerBottom, cx, cy + sp(18), bottomPaint);
    }
}
