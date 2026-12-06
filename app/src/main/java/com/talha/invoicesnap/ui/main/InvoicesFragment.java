package com.talha.invoicesnap.ui.main;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.snackbar.Snackbar;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.databinding.FragmentInvoicesBinding;
import com.talha.invoicesnap.ui.common.InvoiceAdapter;
import com.talha.invoicesnap.ui.detail.InvoiceDetailActivity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class InvoicesFragment extends Fragment {

    private FragmentInvoicesBinding b;
    private InvoicesViewModel vm;
    private InvoiceAdapter adapter;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearch;
    private final Map<Integer, String> chipToCategory = new HashMap<>();
    private String selectedCategory;
    private String query = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = FragmentInvoicesBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(InvoicesViewModel.class);

        adapter = new InvoiceAdapter(inv -> startActivity(new Intent(requireContext(), InvoiceDetailActivity.class)
                .putExtra(InvoiceDetailActivity.EXTRA_ID, inv.id)));
        b.rvInvoices.setLayoutManager(new LinearLayoutManager(requireContext()));
        b.rvInvoices.setAdapter(adapter);
        attachSwipeToDelete();

        b.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int b2, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                query = s.toString().trim();
                if (pendingSearch != null) {
                    handler.removeCallbacks(pendingSearch);
                }
                pendingSearch = () -> vm.setQuery(query);
                handler.postDelayed(pendingSearch, 250);
            }
        });

        buildTypeChips();
        vm.categories.observe(getViewLifecycleOwner(), this::buildChips);
        vm.invoices.observe(getViewLifecycleOwner(), list -> {
            adapter.submitList(list);
            boolean empty = list == null || list.isEmpty();
            b.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
            boolean filtering = !query.isEmpty() || selectedCategory != null;
            b.tvEmpty.setText(filtering ? R.string.no_results : R.string.no_invoices_hint);
        });
    }

    private void buildTypeChips() {
        String[] labels = {getString(R.string.all_types), getString(R.string.type_purchases),
                getString(R.string.type_sales_plural), getString(R.string.unpaid_only)};
        int[] ids = new int[labels.length];
        for (int i = 0; i < labels.length; i++) {
            Chip c = (Chip) getLayoutInflater().inflate(R.layout.chip_filter, b.typeGroup, false);
            c.setId(View.generateViewId());
            c.setText(labels[i]);
            ids[i] = c.getId();
            b.typeGroup.addView(c);
        }
        b.typeGroup.check(ids[0]);
        b.typeGroup.setOnCheckedStateChangeListener((group, checked) -> {
            if (checked.isEmpty()) {
                return;
            }
            int id = checked.get(0);
            if (id == ids[1]) {
                vm.setType(com.talha.invoicesnap.data.Invoice.TYPE_PURCHASE, false);
            } else if (id == ids[2]) {
                vm.setType(com.talha.invoicesnap.data.Invoice.TYPE_SALES, false);
            } else if (id == ids[3]) {
                vm.setType(null, true);
            } else {
                vm.setType(null, false);
            }
        });
    }

    private void buildChips(List<Category> categories) {
        adapter.setCategories(categories);
        b.chipGroup.setOnCheckedStateChangeListener(null);
        b.chipGroup.removeAllViews();
        chipToCategory.clear();

        Chip all = newChip(getString(R.string.all), null);
        all.setChecked(selectedCategory == null);
        for (Category c : categories) {
            Chip chip = newChip(c.name, c.id);
            chip.setChecked(c.id.equals(selectedCategory));
        }
        b.chipGroup.setOnCheckedStateChangeListener((group, ids) -> {
            selectedCategory = ids.isEmpty() ? null : chipToCategory.get(ids.get(0));
            vm.setCategory(selectedCategory);
        });
    }

    private Chip newChip(String text, String categoryId) {
        Chip chip = (Chip) getLayoutInflater().inflate(R.layout.chip_filter, b.chipGroup, false);
        chip.setId(View.generateViewId());
        chip.setText(text);
        chipToCategory.put(chip.getId(), categoryId);
        b.chipGroup.addView(chip);
        return chip;
    }

    private void attachSwipeToDelete() {
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh,
                                  @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
                int pos = vh.getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) {
                    return;
                }
                Invoice inv = adapter.getInvoiceAt(pos);
                vm.delete(inv, items -> {
                    if (b == null) {
                        return;
                    }
                    Snackbar.make(b.getRoot(), R.string.invoice_deleted, Snackbar.LENGTH_LONG)
                            .setAction(R.string.undo, v -> vm.restore(inv, items))
                            .show();
                });
            }
        }).attachToRecyclerView(b.rvInvoices);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (pendingSearch != null) {
            handler.removeCallbacks(pendingSearch);
        }
        b = null;
    }
}
