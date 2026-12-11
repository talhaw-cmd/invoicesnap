package com.talha.invoicesnap.ui.inventory;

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
import androidx.lifecycle.LiveData;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.BizRepository;
import com.talha.invoicesnap.data.ProductStock;
import com.talha.invoicesnap.databinding.FragmentInventoryBinding;
import com.talha.invoicesnap.ui.common.RowAdapter;
import com.talha.invoicesnap.util.BarcodeHelper;
import com.talha.invoicesnap.util.MoneyUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.util.List;

/** Inventory tab: products with live stock, search, barcode lookup and add. */
public class InventoryFragment extends Fragment {

    private FragmentInventoryBinding b;
    private BizRepository biz;
    private RowAdapter<ProductStock> adapter;
    private LiveData<List<ProductStock>> source;
    private String currency;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pending;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = FragmentInventoryBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        biz = BizRepository.get(requireContext());
        currency = new PrefsManager(requireContext()).getCurrency();

        adapter = new RowAdapter<>((ps, title, sub, right, rightSub, row) -> {
            title.setText(ps.product.name);
            StringBuilder s = new StringBuilder();
            if (ps.product.sku != null && !ps.product.sku.isEmpty()) {
                s.append(ps.product.sku);
            }
            if (ps.product.category != null && !ps.product.category.isEmpty()) {
                s.append(s.length() > 0 ? " · " : "").append(ps.product.category);
            }
            sub.setText(s.length() == 0 ? getString(R.string.no_sku) : s);
            right.setText(trim(ps.stock) + " " + (ps.product.unit == null || ps.product.unit.isEmpty() ? "pcs" : ps.product.unit));
            if (ps.isLow()) {
                right.setTextColor(requireContext().getColor(R.color.error));
                rightSub.setText(R.string.low_stock);
            } else {
                rightSub.setText(MoneyUtil.format(ps.product.sellingPrice, currency));
            }
            row.setOnClickListener(v -> startActivity(new Intent(requireContext(), ProductActivity.class)
                    .putExtra(ProductActivity.EXTRA_ID, ps.product.id)));
        });
        b.rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        b.rv.setAdapter(adapter);

        b.btnAdd.setOnClickListener(v -> startActivity(new Intent(requireContext(), ProductActivity.class)));
        b.btnScan.setOnClickListener(v -> BarcodeHelper.scan(requireActivity(), code ->
                biz.findByBarcode(code, p -> {
                    Intent i = new Intent(requireContext(), ProductActivity.class);
                    if (p != null) {
                        i.putExtra(ProductActivity.EXTRA_ID, p.id);
                    } else {
                        i.putExtra(ProductActivity.EXTRA_BARCODE, code);
                    }
                    startActivity(i);
                })));
        b.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int c, int a) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (pending != null) {
                    handler.removeCallbacks(pending);
                }
                String q = s.toString().trim();
                pending = () -> load(q);
                handler.postDelayed(pending, 250);
            }
        });
        load("");
    }

    private void load(String q) {
        if (b == null) {
            return;
        }
        if (source != null) {
            source.removeObservers(getViewLifecycleOwner());
        }
        source = biz.observeProducts(q);
        source.observe(getViewLifecycleOwner(), list -> {
            adapter.setItems(list);
            b.tvEmpty.setVisibility(list == null || list.isEmpty() ? View.VISIBLE : View.GONE);
            double value = 0;
            int low = 0;
            if (list != null) {
                for (ProductStock p : list) {
                    if (p.stock > 0) {
                        value += p.stock * p.product.purchasePrice;
                    }
                    if (p.isLow()) {
                        low++;
                    }
                }
            }
            b.tvSummary.setText(getString(R.string.inventory_summary, MoneyUtil.format(value, currency), low));
        });
    }

    static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.format(java.util.Locale.US, "%.2f", v);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
