package com.talha.invoicesnap.ui.main;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.CategoryTotal;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.databinding.FragmentReportsBinding;
import com.talha.invoicesnap.ui.common.CategoryUi;
import com.talha.invoicesnap.util.ExportUtil;
import com.talha.invoicesnap.util.MoneyUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ReportsFragment extends Fragment {

    private static final ExecutorService EXPORT_EXEC = Executors.newSingleThreadExecutor();

    private FragmentReportsBinding b;
    private ReportsViewModel vm;
    private List<CategoryTotal> totals;
    private List<Category> categories;
    private double total;
    private int count;
    private String currency = "PKR";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = FragmentReportsBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(ReportsViewModel.class);
        currency = new PrefsManager(requireContext()).getCurrency();

        int[] chipIds = {R.id.chipMonth, R.id.chip30, R.id.chipYear, R.id.chipAll};
        b.periodGroup.check(chipIds[vm.getPeriod()]);
        b.periodGroup.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            int id = ids.get(0);
            for (int i = 0; i < chipIds.length; i++) {
                if (chipIds[i] == id) {
                    vm.setPeriod(i);
                }
            }
        });

        vm.total.observe(getViewLifecycleOwner(), t -> {
            total = t == null ? 0 : t;
            bindSummary();
        });
        vm.count.observe(getViewLifecycleOwner(), c -> {
            count = c == null ? 0 : c;
            bindSummary();
        });
        vm.categories.observe(getViewLifecycleOwner(), list -> {
            categories = list;
            bindBreakdown();
        });
        vm.categoryTotals.observe(getViewLifecycleOwner(), list -> {
            totals = list;
            bindBreakdown();
        });

        b.btnSummary.setOnClickListener(v -> com.talha.invoicesnap.insights.SummaryDialog.show(requireActivity()));
        b.btnCsv.setOnClickListener(v -> export(false));
        b.btnPdf.setOnClickListener(v -> export(true));
    }

    private void bindSummary() {
        if (b == null) {
            return;
        }
        b.tvTotal.setText(MoneyUtil.format(total, currency));
        b.tvCount.setText(String.valueOf(count));
        b.tvAverage.setText(MoneyUtil.format(count == 0 ? 0 : total / count, currency));
    }

    private void bindBreakdown() {
        if (b == null || categories == null) {
            return;
        }
        CategoryUi.bindBreakdown(requireContext(), b.donut, b.breakdownContainer,
                b.tvEmptyBreakdown, totals, categories, currency);
    }

    private void export(boolean pdf) {
        vm.loadForExport(list -> {
            if (b == null) {
                return;
            }
            if (list == null || list.isEmpty()) {
                Snackbar.make(b.getRoot(), R.string.nothing_to_export, Snackbar.LENGTH_SHORT).show();
                return;
            }
            final android.content.Context ctx = requireContext().getApplicationContext();
            final List<Category> cats = categories;
            final String label = periodLabel();
            final String cur = currency;
            EXPORT_EXEC.execute(() -> {
                try {
                    File file = pdf ? ExportUtil.writePdf(ctx, list, cats, label, cur)
                            : ExportUtil.writeCsv(ctx, list, cats);
                    if (getActivity() != null) {
                        getActivity().runOnUiThread(() -> {
                            if (isAdded()) {
                                ExportUtil.share(requireContext(), file, pdf ? "application/pdf" : "text/csv");
                            }
                        });
                    }
                } catch (Exception e) {
                    if (getActivity() != null) {
                        getActivity().runOnUiThread(() -> {
                            if (b != null) {
                                Snackbar.make(b.getRoot(), R.string.export_failed, Snackbar.LENGTH_LONG).show();
                            }
                        });
                    }
                }
            });
        });
    }

    private String periodLabel() {
        switch (vm.getPeriod()) {
            case ReportsViewModel.PERIOD_30_DAYS:
                return getString(R.string.period_30);
            case ReportsViewModel.PERIOD_YEAR:
                return getString(R.string.period_year);
            case ReportsViewModel.PERIOD_ALL:
                return getString(R.string.period_all);
            default:
                return getString(R.string.period_month);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
