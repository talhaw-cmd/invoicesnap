package com.talha.invoicesnap.ui.common;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.CategoryTotal;
import com.talha.invoicesnap.databinding.ItemCategoryBarBinding;
import com.talha.invoicesnap.ui.views.DonutChartView;
import com.talha.invoicesnap.util.MoneyUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Shared helpers for showing categories (colours, names, the donut + legend breakdown). */
public final class CategoryUi {

    private CategoryUi() {
    }

    public static Map<String, Category> byId(List<Category> list) {
        Map<String, Category> map = new HashMap<>();
        if (list != null) {
            for (Category c : list) {
                map.put(c.id, c);
            }
        }
        return map;
    }

    public static String name(Map<String, Category> map, String id) {
        Category c = id == null ? null : map.get(id);
        return c == null ? "Other" : c.name;
    }

    public static int color(Map<String, Category> map, String id) {
        Category c = id == null ? null : map.get(id);
        return c == null ? Color.parseColor("#757575") : c.color;
    }

    /** Tints a round dot drawable (bg_dot) with the category colour. */
    public static void tint(View dot, int color) {
        dot.getBackground().mutate().setColorFilter(color, PorterDuff.Mode.SRC_IN);
    }

    /** Fills the donut and the legend rows for a list of category totals. */
    public static void bindBreakdown(Context context, DonutChartView donut, LinearLayout container,
                                     View emptyView, List<CategoryTotal> totals,
                                     List<Category> categories, String currency) {
        Map<String, Category> map = byId(categories);
        container.removeAllViews();
        double sum = 0;
        if (totals != null) {
            for (CategoryTotal t : totals) {
                sum += t.total;
            }
        }
        if (totals == null || totals.isEmpty() || sum <= 0) {
            donut.setData(new ArrayList<>(), new ArrayList<>());
            donut.setCenterText("", "");
            emptyView.setVisibility(View.VISIBLE);
            return;
        }
        emptyView.setVisibility(View.GONE);
        List<Float> values = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        LayoutInflater inflater = LayoutInflater.from(context);
        for (CategoryTotal t : totals) {
            values.add((float) t.total);
            int color = color(map, t.categoryId);
            colors.add(color);

            ItemCategoryBarBinding row = ItemCategoryBarBinding.inflate(inflater, container, false);
            row.tvName.setText(name(map, t.categoryId));
            int pct = (int) Math.round(t.total / sum * 100);
            row.tvAmount.setText(MoneyUtil.format(t.total, currency) + "  (" + pct + "%)");
            tint(row.dot, color);
            row.bar.setProgress(pct);
            row.bar.setIndicatorColor(color);
            container.addView(row.getRoot(), new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        donut.setData(values, colors);
        donut.setCenterText(MoneyUtil.format(sum, currency), totals.size() + " categories");
    }
}
