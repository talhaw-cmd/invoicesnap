package com.talha.invoicesnap.ui.business;

import android.os.Bundle;
import android.view.View;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.ReportBuilder;
import com.talha.invoicesnap.data.ReportTable;
import com.talha.invoicesnap.databinding.ActivityReportsHubBinding;
import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.ExportUtil;

import java.io.File;
import java.util.Calendar;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Business reports: pick a report and a period, read it on screen, export as CSV (Excel) or PDF. */
public class BusinessReportsActivity extends AppCompatActivity {

    private static final String[] KINDS = {ReportBuilder.SALES, ReportBuilder.PURCHASES, ReportBuilder.PNL,
            ReportBuilder.INVENTORY, ReportBuilder.CUSTOMERS, ReportBuilder.SUPPLIERS};
    private static final int[] KIND_NAMES = {R.string.report_sales, R.string.report_purchases, R.string.report_pnl,
            R.string.report_inventory, R.string.report_customers, R.string.report_suppliers};
    private static final int[] PERIOD_NAMES = {R.string.period_this_month, R.string.period_last_month,
            R.string.period_this_year, R.string.period_all};

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private ActivityReportsHubBinding b;
    private int kind = 0;
    private int period = 0;
    private ReportTable current;
    private int requestId = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityReportsHubBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        b.toolbar.setNavigationOnClickListener(v -> finish());

        addChips(b.kindGroup, KIND_NAMES, i -> {
            kind = i;
            load();
        });
        addChips(b.periodGroup, PERIOD_NAMES, i -> {
            period = i;
            load();
        });
        b.btnCsv.setOnClickListener(v -> export(false));
        b.btnPdf.setOnClickListener(v -> export(true));
        load();
    }

    private interface Pick {
        void on(int index);
    }

    private void addChips(ChipGroup group, int[] names, Pick pick) {
        for (int i = 0; i < names.length; i++) {
            Chip c = new Chip(this);
            c.setId(View.generateViewId());
            c.setText(names[i]);
            c.setCheckable(true);
            c.setChecked(i == 0);
            final int index = i;
            c.setOnClickListener(v -> pick.on(index));
            group.addView(c);
        }
    }

    private long[] range() {
        switch (period) {
            case 1:
                return DateUtil.monthBounds(1);
            case 2: {
                Calendar c = Calendar.getInstance();
                int y = c.get(Calendar.YEAR);
                Calendar s = Calendar.getInstance();
                s.set(y, Calendar.JANUARY, 1, 0, 0, 0);
                Calendar e = Calendar.getInstance();
                e.set(y, Calendar.DECEMBER, 31, 23, 59, 59);
                return new long[]{s.getTimeInMillis(), e.getTimeInMillis()};
            }
            case 3:
                return new long[]{0L, DateUtil.farFuture()};
            default:
                return DateUtil.monthBounds(0);
        }
    }

    private void load() {
        final int id = ++requestId;
        b.progress.setVisibility(View.VISIBLE);
        final long[] r = range();
        final String kindKey = KINDS[kind];
        final String label = getString(PERIOD_NAMES[period]);
        io.execute(() -> {
            ReportTable t;
            try {
                t = ReportBuilder.build(getApplicationContext(), kindKey, r[0], r[1], label);
            } catch (RuntimeException e) {
                t = null;
            }
            final ReportTable result = t;
            runOnUiThread(() -> {
                if (isFinishing() || id != requestId) {
                    return;
                }
                b.progress.setVisibility(View.GONE);
                current = result;
                render();
            });
        });
    }

    private void render() {
        b.table.removeAllViews();
        if (current == null) {
            b.tvReportTitle.setText(R.string.report_failed);
            b.tvReportSub.setText("");
            return;
        }
        b.tvReportTitle.setText(current.title);
        b.tvReportSub.setText(current.subtitle);
        addRow(current.headers.toArray(new String[0]), true);
        for (String[] row : current.rows) {
            boolean strong = row.length > 0 && row[0] != null && (row[0].startsWith("TOTAL")
                    || row[0].startsWith("PROFIT") || row[0].startsWith("EXPENSES"));
            addRow(row, strong);
        }
        if (current.rows.size() <= 1 && !ReportBuilder.PNL.equals(KINDS[kind])) {
            b.tvReportSub.setText(current.subtitle + "  -  " + getString(R.string.report_empty));
        }
    }

    private void addRow(String[] cells, boolean bold) {
        TableRow tr = new TableRow(this);
        int pad = (int) (getResources().getDisplayMetrics().density * 6);
        for (String c : cells) {
            TextView tv = new TextView(this);
            tv.setText(c == null ? "" : c);
            tv.setPadding(pad, pad, pad * 2, pad);
            tv.setTextSize(12);
            if (bold) {
                tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
            }
            tr.addView(tv);
        }
        b.table.addView(tr, new TableLayout.LayoutParams(TableLayout.LayoutParams.WRAP_CONTENT,
                TableLayout.LayoutParams.WRAP_CONTENT));
    }

    private void export(boolean pdf) {
        final ReportTable t = current;
        if (t == null) {
            return;
        }
        io.execute(() -> {
            try {
                File f = pdf ? ExportUtil.writeTablePdf(this, t) : ExportUtil.writeTableCsv(this, t);
                runOnUiThread(() -> ExportUtil.share(this, f, pdf ? "application/pdf" : "text/csv"));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, R.string.export_failed, Toast.LENGTH_LONG).show());
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }
}
