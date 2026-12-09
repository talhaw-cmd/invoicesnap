package com.talha.invoicesnap.ui.budgets;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.Budget;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.CategoryTotal;
import com.talha.invoicesnap.databinding.ActivityBudgetsBinding;
import com.talha.invoicesnap.databinding.DialogBudgetBinding;
import com.talha.invoicesnap.util.MoneyUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Per-category monthly budgets with progress bars. Stored on the phone (Room). */
public class BudgetsActivity extends AppCompatActivity {

    private ActivityBudgetsBinding b;
    private BudgetsViewModel vm;
    private Adapter adapter;
    private List<Category> categories;
    private final Map<String, Double> limits = new HashMap<>();
    private final Map<String, Double> spent = new HashMap<>();
    private String currency = "PKR";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityBudgetsBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        b.toolbar.setNavigationOnClickListener(v -> finish());
        currency = new PrefsManager(this).getCurrency();
        vm = new ViewModelProvider(this).get(BudgetsViewModel.class);

        adapter = new Adapter();
        b.rvBudgets.setLayoutManager(new LinearLayoutManager(this));
        b.rvBudgets.setAdapter(adapter);

        vm.categories.observe(this, list -> {
            categories = list;
            adapter.notifyDataSetChanged();
        });
        vm.budgets.observe(this, list -> {
            limits.clear();
            if (list != null) {
                for (Budget bd : list) {
                    limits.put(bd.categoryId, bd.monthlyLimit);
                }
            }
            adapter.notifyDataSetChanged();
        });
        vm.spent.observe(this, list -> {
            spent.clear();
            if (list != null) {
                for (CategoryTotal t : list) {
                    spent.put(t.categoryId, t.total);
                }
            }
            adapter.notifyDataSetChanged();
        });
    }

    private void editBudget(Category c) {
        DialogBudgetBinding d = DialogBudgetBinding.inflate(getLayoutInflater());
        Double cur = limits.get(c.id);
        if (cur != null) {
            d.etLimit.setText(MoneyUtil.plain(cur));
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.budget_set_title, c.name))
                .setView(d.getRoot())
                .setPositiveButton(R.string.save, (dlg, w) -> {
                    double v = MoneyUtil.parse(d.etLimit.getText() == null ? "" : d.etLimit.getText().toString());
                    vm.setBudget(c.id, v, ok -> {
                        if (Boolean.TRUE.equals(ok)) {
                            Toast.makeText(this, R.string.budget_saved, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.VH> {

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_budget, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Category c = categories.get(position);
            h.name.setText(c.name);
            h.dot.getBackground().mutate().setTint(c.color);
            Double limit = limits.get(c.id);
            Double s = spent.get(c.id);
            double sp = s == null ? 0 : s;
            if (limit == null || limit <= 0) {
                h.status.setText(R.string.budget_none);
                h.progress.setVisibility(View.GONE);
            } else {
                int pct = (int) Math.round(sp / limit * 100);
                h.status.setText(getString(R.string.budget_status, MoneyUtil.format(sp, currency),
                        MoneyUtil.format(limit, currency), pct));
                h.progress.setVisibility(View.VISIBLE);
                h.progress.setProgress(Math.min(pct, 100));
                int color = pct >= 100 ? R.color.error : pct >= 80 ? R.color.warning : R.color.success;
                h.progress.setIndicatorColor(ContextCompat.getColor(BudgetsActivity.this, color));
            }
            h.itemView.setOnClickListener(v -> editBudget(c));
        }

        @Override
        public int getItemCount() {
            return categories == null ? 0 : categories.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final TextView name;
            final TextView status;
            final View dot;
            final LinearProgressIndicator progress;

            VH(View v) {
                super(v);
                name = v.findViewById(R.id.tvName);
                status = v.findViewById(R.id.tvStatus);
                dot = v.findViewById(R.id.dot);
                progress = v.findViewById(R.id.progress);
            }
        }
    }
}
