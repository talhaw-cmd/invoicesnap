package com.talha.invoicesnap.ui.categories;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.CategoryTotal;
import com.talha.invoicesnap.databinding.ActivityCategoriesBinding;
import com.talha.invoicesnap.databinding.DialogCategoryBinding;
import com.talha.invoicesnap.databinding.ItemCategoryBinding;
import com.talha.invoicesnap.ui.common.CategoryUi;
import com.talha.invoicesnap.util.MoneyUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CategoriesActivity extends AppCompatActivity {

    private static final String[] PALETTE = {
            "#EF6C00", "#43A047", "#1E88E5", "#8E24AA", "#D81B60", "#E53935",
            "#00897B", "#6D4C41", "#3949AB", "#F9A825", "#546E7A", "#757575"};

    private ActivityCategoriesBinding b;
    private CategoriesViewModel vm;
    private CategoryAdapter adapter;
    private String currency;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityCategoriesBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        vm = new ViewModelProvider(this).get(CategoriesViewModel.class);
        currency = new PrefsManager(this).getCurrency();

        b.toolbar.setNavigationOnClickListener(v -> finish());
        adapter = new CategoryAdapter();
        b.rvCategories.setLayoutManager(new LinearLayoutManager(this));
        b.rvCategories.setAdapter(adapter);

        vm.categories.observe(this, adapter::submitList);
        vm.totals.observe(this, list -> {
            Map<String, Double> map = new HashMap<>();
            if (list != null) {
                for (CategoryTotal t : list) {
                    map.put(t.categoryId, t.total);
                }
            }
            adapter.setSpent(map);
        });
        b.fabAdd.setOnClickListener(v -> showEditor(null));
    }

    private void showEditor(Category existing) {
        DialogCategoryBinding d = DialogCategoryBinding.inflate(LayoutInflater.from(this));
        final int[] chosen = {existing == null ? Color.parseColor(PALETTE[0]) : existing.color};
        if (existing != null) {
            d.etName.setText(existing.name);
        }

        List<View> swatches = new java.util.ArrayList<>();
        int size = (int) (36 * getResources().getDisplayMetrics().density);
        int margin = (int) (6 * getResources().getDisplayMetrics().density);
        for (String hex : PALETTE) {
            int color = Color.parseColor(hex);
            View v = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(color);
            v.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(margin, margin, margin, margin);
            v.setLayoutParams(lp);
            v.setAlpha(color == chosen[0] ? 1f : 0.35f);
            v.setOnClickListener(x -> {
                chosen[0] = color;
                for (View s : swatches) {
                    s.setAlpha(s == x ? 1f : 0.35f);
                }
            });
            swatches.add(v);
            d.colorRow.addView(v);
        }

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? R.string.add_category : R.string.edit_category)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();
        dialog.setOnShowListener(x -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String name = d.etName.getText() == null ? "" : d.etName.getText().toString().trim();
                    if (name.isEmpty()) {
                        d.tilName.setError(getString(R.string.err_name_required));
                        return;
                    }
                    Category c = existing != null ? existing : new Category();
                    c.name = name;
                    c.color = chosen[0];
                    vm.save(c);
                    dialog.dismiss();
                }));
        dialog.show();
    }

    private void confirmDelete(Category c) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.action_delete)
                .setMessage(getString(R.string.delete_category_confirm, c.name))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.action_delete, (dlg, w) -> vm.delete(c))
                .show();
    }

    private class CategoryAdapter extends ListAdapter<Category, CategoryAdapter.VH> {

        private Map<String, Double> spent = new HashMap<>();

        CategoryAdapter() {
            super(new DiffUtil.ItemCallback<Category>() {
                @Override
                public boolean areItemsTheSame(@NonNull Category a, @NonNull Category b) {
                    return a.id.equals(b.id);
                }

                @Override
                public boolean areContentsTheSame(@NonNull Category a, @NonNull Category b) {
                    return a.color == b.color && a.name.equals(b.name);
                }
            });
        }

        void setSpent(Map<String, Double> map) {
            spent = map;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemCategoryBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Category c = getItem(position);
            h.b.tvName.setText(c.name);
            Double s = spent.get(c.id);
            h.b.tvSpent.setText(getString(R.string.spent_fmt, MoneyUtil.format(s == null ? 0 : s, currency)));
            CategoryUi.tint(h.b.dot, c.color);
            boolean locked = Category.OTHER_ID.equals(c.id);
            h.b.btnDelete.setVisibility(locked ? View.GONE : View.VISIBLE);
            h.b.btnDelete.setOnClickListener(v -> confirmDelete(c));
            h.b.getRoot().setOnClickListener(v -> {
                if (!locked) {
                    showEditor(c);
                }
            });
        }

        class VH extends RecyclerView.ViewHolder {
            final ItemCategoryBinding b;

            VH(ItemCategoryBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }
}
