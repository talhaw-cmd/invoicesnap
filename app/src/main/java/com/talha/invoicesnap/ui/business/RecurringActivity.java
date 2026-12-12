package com.talha.invoicesnap.ui.business;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.BizRepository;
import com.talha.invoicesnap.data.RecurringExpense;
import com.talha.invoicesnap.databinding.ActivityListBinding;
import com.talha.invoicesnap.ui.common.RowAdapter;
import com.talha.invoicesnap.util.MoneyUtil;
import com.talha.invoicesnap.util.PrefsManager;

/** Monthly repeating expenses. A daily job turns each one into an invoice on its day of the month. */
public class RecurringActivity extends AppCompatActivity {

    private String currency;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityListBinding b = ActivityListBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        currency = new PrefsManager(this).getCurrency();
        b.toolbar.setTitle(R.string.recurring_expenses);
        b.toolbar.setNavigationOnClickListener(v -> finish());
        b.tvEmpty.setText(R.string.no_recurring);
        b.fabAdd.setText(R.string.add_recurring);
        b.tvHeader.setVisibility(View.VISIBLE);
        b.tvHeader.setText(R.string.recurring_hint);

        RowAdapter<RecurringExpense> adapter = new RowAdapter<>((r, title, sub, right, rightSub, row) -> {
            title.setText(r.title);
            sub.setText(getString(R.string.recurring_day_fmt, r.dayOfMonth));
            right.setText(MoneyUtil.format(r.amount, currency));
            rightSub.setText(r.active ? R.string.active : R.string.paused);
            row.setOnClickListener(v -> edit(r));
        });
        b.rv.setLayoutManager(new LinearLayoutManager(this));
        b.rv.setAdapter(adapter);
        BizRepository.get(this).observeRecurring().observe(this, list -> {
            adapter.setItems(list);
            b.tvEmpty.setVisibility(list == null || list.isEmpty() ? View.VISIBLE : View.GONE);
        });
        b.fabAdd.setOnClickListener(v -> edit(null));
    }

    private void edit(RecurringExpense existing) {
        final RecurringExpense r = existing != null ? existing : new RecurringExpense();
        int pad = (int) (getResources().getDisplayMetrics().density * 20);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);
        EditText title = new EditText(this);
        title.setHint(R.string.recurring_title);
        title.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText amount = new EditText(this);
        amount.setHint(R.string.payment_amount);
        amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText day = new EditText(this);
        day.setHint(R.string.recurring_day_hint);
        day.setInputType(InputType.TYPE_CLASS_NUMBER);
        box.addView(title);
        box.addView(amount);
        box.addView(day);
        if (existing != null) {
            title.setText(r.title);
            amount.setText(MoneyUtil.plain(r.amount));
            day.setText(String.valueOf(r.dayOfMonth));
        }
        MaterialAlertDialogBuilder d = new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? R.string.add_recurring : R.string.recurring_expenses)
                .setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (dlg, w) -> {
                    String t = title.getText().toString().trim();
                    double a = parse(amount.getText().toString());
                    int dd = (int) parse(day.getText().toString());
                    if (t.isEmpty() || a <= 0 || dd < 1 || dd > 31) {
                        Toast.makeText(this, R.string.recurring_invalid, Toast.LENGTH_LONG).show();
                        return;
                    }
                    r.title = t;
                    r.amount = a;
                    r.dayOfMonth = dd;
                    BizRepository.get(this).saveRecurring(r, ok -> {
                    });
                });
        if (existing != null) {
            d.setNeutralButton(R.string.action_delete, (dlg, w) -> BizRepository.get(this).deleteRecurring(r.id));
        }
        d.show();
    }

    private static double parse(String s) {
        try {
            return Double.parseDouble(s.trim().replace(",", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
