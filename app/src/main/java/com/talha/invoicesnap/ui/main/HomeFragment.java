package com.talha.invoicesnap.ui.main;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.CategoryTotal;
import com.talha.invoicesnap.databinding.FragmentHomeBinding;
import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.databinding.ItemInsightBinding;
import com.talha.invoicesnap.insights.Insight;
import com.talha.invoicesnap.ui.budgets.BudgetsActivity;
import com.talha.invoicesnap.ui.categories.CategoriesActivity;
import com.talha.invoicesnap.ui.chat.ChatActivity;
import com.talha.invoicesnap.ui.common.CategoryUi;
import com.talha.invoicesnap.ui.common.InvoiceAdapter;
import com.talha.invoicesnap.ui.detail.InvoiceDetailActivity;
import com.talha.invoicesnap.ui.review.ReviewActivity;
import com.talha.invoicesnap.ui.vendors.VendorsActivity;
import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.MoneyUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HomeFragment extends Fragment {

    private FragmentHomeBinding b;
    private List<CategoryTotal> totals;
    private List<Category> categories;
    private String currency = "PKR";
    private InvoiceAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = FragmentHomeBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        DashboardViewModel vm = new ViewModelProvider(this).get(DashboardViewModel.class);
        currency = new PrefsManager(requireContext()).getCurrency();

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String name = user == null ? null : user.getDisplayName();
        String first = name == null || name.trim().isEmpty() ? "" : name.trim().split("\\s+")[0];
        b.tvGreeting.setText(first.isEmpty() ? getString(R.string.hello) : getString(R.string.hello_name, first));
        b.tvMonthLabel.setText(new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(new Date(DateUtil.today())));

        adapter = new InvoiceAdapter(inv -> startActivity(new Intent(requireContext(), InvoiceDetailActivity.class)
                .putExtra(InvoiceDetailActivity.EXTRA_ID, inv.id)));
        b.rvRecent.setLayoutManager(new LinearLayoutManager(requireContext()));
        b.rvRecent.setAdapter(adapter);

        vm.monthTotal.observe(getViewLifecycleOwner(), t ->
                b.tvMonthTotal.setText(com.talha.invoicesnap.util.UiText.amount(requireContext(), MoneyUtil.format(t == null ? 0 : t, currency))));
        vm.monthCount.observe(getViewLifecycleOwner(), c -> {
            int n = c == null ? 0 : c;
            b.tvMonthCount.setText(getResources().getQuantityString(R.plurals.invoices_count, n, n));
        });
        vm.categories.observe(getViewLifecycleOwner(), list -> {
            categories = list;
            adapter.setCategories(list);
            bindBreakdown();
        });
        vm.categoryTotals.observe(getViewLifecycleOwner(), list -> {
            totals = list;
            bindBreakdown();
        });
        vm.recent.observe(getViewLifecycleOwner(), list -> {
            adapter.submitList(list);
            boolean empty = list == null || list.isEmpty();
            b.tvEmptyRecent.setVisibility(empty ? View.VISIBLE : View.GONE);
        });

        b.btnNewSale.setOnClickListener(v -> startActivity(new Intent(requireContext(), com.talha.invoicesnap.ui.sales.SalesInvoiceActivity.class)));
        b.btnReports.setOnClickListener(v -> startActivity(new Intent(requireContext(), com.talha.invoicesnap.ui.business.BusinessReportsActivity.class)));
        b.btnCustomers.setOnClickListener(v -> startActivity(new Intent(requireContext(), com.talha.invoicesnap.ui.parties.PartiesActivity.class)
                .putExtra(com.talha.invoicesnap.ui.parties.PartiesActivity.EXTRA_TYPE, com.talha.invoicesnap.data.Party.CUSTOMER)));
        b.btnSuppliers.setOnClickListener(v -> startActivity(new Intent(requireContext(), com.talha.invoicesnap.ui.parties.PartiesActivity.class)
                .putExtra(com.talha.invoicesnap.ui.parties.PartiesActivity.EXTRA_TYPE, com.talha.invoicesnap.data.Party.SUPPLIER)));
        b.btnSeeAll.setOnClickListener(v -> ((MainActivity) requireActivity()).selectTab(R.id.nav_invoices));
        b.btnManual.setOnClickListener(v -> startActivity(new Intent(requireContext(), ReviewActivity.class)));
        b.btnVendors.setOnClickListener(v -> startActivity(new Intent(requireContext(), VendorsActivity.class)));
        b.btnCategories.setOnClickListener(v -> startActivity(new Intent(requireContext(), CategoriesActivity.class)));
        b.btnAskAi.setOnClickListener(v -> startActivity(new Intent(requireContext(), ChatActivity.class)));
        b.btnAiInsights.setOnClickListener(v -> startActivity(new Intent(requireContext(), com.talha.invoicesnap.ui.smart.AiInsightsActivity.class)));
        b.btnBudgets.setOnClickListener(v -> startActivity(new Intent(requireContext(), BudgetsActivity.class)));
    }

    @Override
    public void onResume() {
        super.onResume();
        AppRepository.get(requireContext()).loadInsights(this::showInsights);
        com.talha.invoicesnap.data.BizRepository.get(requireContext()).loadStats(this::showBiz);
    }

    private void showBiz(com.talha.invoicesnap.data.BizStats s) {
        if (b == null || s == null) {
            return;
        }
        b.tvBizSales.setText(MoneyUtil.format(s.salesMonth, currency));
        b.tvBizPurchases.setText(MoneyUtil.format(s.purchasesMonth, currency));
        double profit = s.profitMonth();
        b.tvBizProfit.setText(MoneyUtil.format(profit, currency));
        b.tvBizProfit.setTextColor(requireContext().getColor(profit >= 0 ? R.color.primary : R.color.error));
        b.tvBizSalesCount.setText(String.valueOf(s.salesCountMonth));
        b.tvBizReceivable.setText(MoneyUtil.format(s.receivables, currency));
        b.tvBizPayable.setText(MoneyUtil.format(s.payables, currency));
        b.tvBizUnpaid.setText(s.overdueCount > 0
                ? getString(R.string.unpaid_overdue_fmt, s.unpaidCount, s.overdueCount)
                : String.valueOf(s.unpaidCount));
        b.tvBizLow.setText(String.valueOf(s.lowStockCount));
        b.barChart.setData(s.monthLabels, s.monthSales, s.monthPurchases);
    }

    private void showInsights(List<Insight> list) {
        if (b == null) {
            return;
        }
        b.insightsContainer.removeAllViews();
        if (list == null || list.isEmpty()) {
            b.cardInsights.setVisibility(View.GONE);
            return;
        }
        b.cardInsights.setVisibility(View.VISIBLE);
        int shown = 0;
        for (Insight i : list) {
            if (shown++ >= 5) {
                break;
            }
            ItemInsightBinding row = ItemInsightBinding.inflate(getLayoutInflater(), b.insightsContainer, false);
            row.tvTitle.setText(i.title);
            row.tvDetail.setText(i.detail);
            int color = i.severity == Insight.ALERT ? R.color.error
                    : i.severity == Insight.WARNING ? R.color.warning : R.color.primary;
            row.dot.getBackground().mutate().setTint(requireContext().getColor(color));
            b.insightsContainer.addView(row.getRoot());
        }
    }

    private void bindBreakdown() {
        if (b == null || categories == null) {
            return;
        }
        CategoryUi.bindBreakdown(requireContext(), b.donut, b.breakdownContainer,
                b.tvEmptyBreakdown, totals, categories, currency);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
