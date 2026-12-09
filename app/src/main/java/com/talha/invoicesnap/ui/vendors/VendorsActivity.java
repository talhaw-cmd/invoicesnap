package com.talha.invoicesnap.ui.vendors;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.VendorStat;
import com.talha.invoicesnap.databinding.ActivityVendorsBinding;
import com.talha.invoicesnap.databinding.ItemVendorBinding;
import com.talha.invoicesnap.util.MoneyUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.util.ArrayList;

/**
 * Vendor list shown with a classic ListView (an AdapterView) and a custom ArrayAdapter,
 * using the ViewHolder pattern. The invoice screens use RecyclerView adapters instead.
 */
public class VendorsActivity extends AppCompatActivity {

    private ActivityVendorsBinding b;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityVendorsBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        String currency = new PrefsManager(this).getCurrency();

        b.toolbar.setNavigationOnClickListener(v -> finish());
        VendorAdapter adapter = new VendorAdapter(this, currency);
        b.lvVendors.setAdapter(adapter);

        new ViewModelProvider(this).get(VendorsViewModel.class).vendors.observe(this, list -> {
            adapter.clear();
            if (list != null) {
                adapter.addAll(list);
            }
            b.tvEmpty.setVisibility(adapter.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private static class VendorAdapter extends ArrayAdapter<VendorStat> {

        private final String currency;
        private final LayoutInflater inflater;

        VendorAdapter(Context context, String currency) {
            super(context, 0, new ArrayList<>());
            this.currency = currency;
            this.inflater = LayoutInflater.from(context);
        }

        @NonNull
        @Override
        public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
            ItemVendorBinding row;
            if (convertView == null) {
                row = ItemVendorBinding.inflate(inflater, parent, false);
                row.getRoot().setTag(row); // ViewHolder pattern
            } else {
                row = (ItemVendorBinding) convertView.getTag();
            }
            VendorStat v = getItem(position);
            String name = v == null || v.name == null || v.name.trim().isEmpty()
                    ? getContext().getString(R.string.unknown_vendor) : v.name;
            row.tvName.setText(name);
            row.tvInitial.setText(name.substring(0, 1).toUpperCase());
            int count = v == null ? 0 : v.count;
            row.tvCount.setText(getContext().getResources().getQuantityString(R.plurals.invoices_count, count, count));
            row.tvTotal.setText(MoneyUtil.format(v == null ? 0 : v.total, currency));
            return row.getRoot();
        }
    }
}
