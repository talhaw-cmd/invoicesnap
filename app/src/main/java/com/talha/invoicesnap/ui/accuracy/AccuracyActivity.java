package com.talha.invoicesnap.ui.accuracy;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.FieldAccuracy;
import com.talha.invoicesnap.databinding.ActivityAccuracyBinding;
import com.talha.invoicesnap.databinding.ItemAccuracyBinding;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Shows how often the AI got each field right, based on the user's own review of every scan.
 * This is the measured-accuracy evidence for the project report.
 */
public class AccuracyActivity extends AppCompatActivity {

    private static final List<String> FIELDS = Arrays.asList("vendor", "invoiceNo", "date", "subtotal", "tax", "total");

    private ActivityAccuracyBinding b;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityAccuracyBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        b.toolbar.setNavigationOnClickListener(v -> finish());

        new ViewModelProvider(this).get(AccuracyViewModel.class).accuracy.observe(this, this::bind);
    }

    private void bind(List<FieldAccuracy> rows) {
        b.fieldsContainer.removeAllViews();
        if (rows == null || rows.isEmpty()) {
            b.content.setVisibility(View.GONE);
            b.tvEmpty.setVisibility(View.VISIBLE);
            return;
        }
        b.content.setVisibility(View.VISIBLE);
        b.tvEmpty.setVisibility(View.GONE);

        // key = field + "|" + source
        Map<String, int[]> map = new HashMap<>();
        int[] gem = {0, 0};
        int[] ocr = {0, 0};
        for (FieldAccuracy r : rows) {
            map.put(r.field + "|" + r.source, new int[]{r.total, r.correctCount});
            int[] target = "GEMINI".equals(r.source) ? gem : ocr;
            target[0] += r.total;
            target[1] += r.correctCount;
        }

        b.tvGeminiOverall.setText(pct(gem));
        b.tvGeminiCount.setText(getString(R.string.fields_checked, gem[0]));
        b.tvOcrOverall.setText(pct(ocr));
        b.tvOcrCount.setText(getString(R.string.fields_checked, ocr[0]));

        for (String field : FIELDS) {
            ItemAccuracyBinding row = ItemAccuracyBinding.inflate(LayoutInflater.from(this), b.fieldsContainer, false);
            row.tvField.setText(fieldLabel(field));
            row.tvGemini.setText(cell(map.get(field + "|GEMINI")));
            row.tvOcr.setText(cell(map.get(field + "|OCR")));
            b.fieldsContainer.addView(row.getRoot());
        }
    }

    private String fieldLabel(String f) {
        switch (f) {
            case "vendor":
                return getString(R.string.vendor);
            case "invoiceNo":
                return getString(R.string.invoice_no);
            case "date":
                return getString(R.string.date);
            case "subtotal":
                return getString(R.string.subtotal);
            case "tax":
                return getString(R.string.tax);
            default:
                return getString(R.string.total);
        }
    }

    private static String pct(int[] v) {
        return v[0] == 0 ? "-" : Math.round(v[1] * 100f / v[0]) + "%";
    }

    private static String cell(int[] v) {
        return v == null || v[0] == 0 ? "-" : Math.round(v[1] * 100f / v[0]) + "%  (" + v[1] + "/" + v[0] + ")";
    }
}
