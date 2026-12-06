package com.talha.invoicesnap.ui.common;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.databinding.ItemInvoiceBinding;
import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.MoneyUtil;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class InvoiceAdapter extends ListAdapter<Invoice, InvoiceAdapter.VH> {

    public interface OnClick {
        void onClick(Invoice invoice);
    }

    private final OnClick onClick;
    private Map<String, Category> categories = new HashMap<>();

    public InvoiceAdapter(OnClick onClick) {
        super(new DiffUtil.ItemCallback<Invoice>() {
            @Override
            public boolean areItemsTheSame(@NonNull Invoice a, @NonNull Invoice b) {
                return a.id.equals(b.id);
            }

            @Override
            public boolean areContentsTheSame(@NonNull Invoice a, @NonNull Invoice b) {
                return a.updatedAt == b.updatedAt && a.synced == b.synced && a.total == b.total
                        && eq(a.vendorName, b.vendorName) && eq(a.categoryId, b.categoryId)
                        && a.date == b.date && a.status.equals(b.status) && a.paidAmount == b.paidAmount;
            }

            private boolean eq(String x, String y) {
                return x == null ? y == null : x.equals(y);
            }
        });
        this.onClick = onClick;
    }

    public void setCategories(List<Category> list) {
        categories = CategoryUi.byId(list);
        notifyDataSetChanged();
    }

    public Invoice getInvoiceAt(int position) {
        return getItem(position);
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemInvoiceBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Invoice inv = getItem(position);
        String vendor = inv.vendorName == null || inv.vendorName.trim().isEmpty() ? "Unknown vendor" : inv.vendorName;
        h.b.tvVendor.setText(vendor);
        h.b.tvInitial.setText(vendor.substring(0, 1).toUpperCase());
        CategoryUi.tint(h.b.tvInitial, CategoryUi.color(categories, inv.categoryId));
        StringBuilder meta = new StringBuilder(DateUtil.format(inv.date));
        meta.append(" · ").append(CategoryUi.name(categories, inv.categoryId));
        if (inv.invoiceNo != null && !inv.invoiceNo.isEmpty()) {
            meta.append(" · #").append(inv.invoiceNo);
        }
        android.content.Context ctx = h.itemView.getContext();
        if (Invoice.TYPE_SALES.equals(inv.type)) {
            meta.append(" · ").append(ctx.getString(com.talha.invoicesnap.R.string.type_sales));
        }
        if (!Invoice.STATUS_PAID.equals(inv.status)) {
            meta.append(" · ").append(ctx.getString(Invoice.STATUS_PARTIAL.equals(inv.status)
                    ? com.talha.invoicesnap.R.string.status_partial : com.talha.invoicesnap.R.string.status_unpaid));
        }
        h.b.tvMeta.setText(meta);
        h.b.tvTotal.setText(MoneyUtil.format(inv.total, inv.currency));
        h.b.ivUnsynced.setVisibility(inv.synced ? View.GONE : View.VISIBLE);
        h.b.getRoot().setOnClickListener(v -> onClick.onClick(inv));
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemInvoiceBinding b;

        VH(ItemInvoiceBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
