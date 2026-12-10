package com.talha.invoicesnap.ui.parties;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.BizRepository;
import com.talha.invoicesnap.data.Party;
import com.talha.invoicesnap.data.PartyStat;
import com.talha.invoicesnap.databinding.ActivityListBinding;
import com.talha.invoicesnap.ui.common.RowAdapter;
import com.talha.invoicesnap.util.MoneyUtil;
import com.talha.invoicesnap.util.PrefsManager;

/** Customers or suppliers list with balances. Extra {@link #EXTRA_TYPE} picks which. */
public class PartiesActivity extends AppCompatActivity {

    public static final String EXTRA_TYPE = "party_type";

    private ActivityListBinding b;
    private String type;
    private RowAdapter<PartyStat> adapter;
    private String currency;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityListBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        type = Party.SUPPLIER.equals(getIntent().getStringExtra(EXTRA_TYPE)) ? Party.SUPPLIER : Party.CUSTOMER;
        boolean customers = Party.CUSTOMER.equals(type);
        currency = new PrefsManager(this).getCurrency();

        b.toolbar.setTitle(customers ? R.string.customers : R.string.suppliers);
        b.toolbar.setNavigationOnClickListener(v -> finish());
        b.tvEmpty.setText(customers ? R.string.no_customers : R.string.no_suppliers);
        b.fabAdd.setText(customers ? R.string.add_customer : R.string.add_supplier);

        adapter = new RowAdapter<>((p, title, sub, right, rightSub, row) -> {
            title.setText(p.name);
            sub.setText(getResources().getQuantityString(R.plurals.invoices_count, p.invoiceCount, p.invoiceCount));
            right.setText(MoneyUtil.format(p.outstanding, currency));
            if (p.outstanding > 0) {
                right.setTextColor(getColor(R.color.error));
                rightSub.setText(customers ? R.string.they_owe_you : R.string.you_owe);
            } else {
                rightSub.setText(R.string.settled);
            }
            row.setOnClickListener(v -> startActivity(new Intent(this, PartyDetailActivity.class)
                    .putExtra(PartyDetailActivity.EXTRA_ID, p.id)));
        });
        b.rv.setLayoutManager(new LinearLayoutManager(this));
        b.rv.setAdapter(adapter);

        BizRepository repo = BizRepository.get(this);
        repo.observeParties(type).observe(this, list -> {
            adapter.setItems(list);
            b.tvEmpty.setVisibility(list == null || list.isEmpty() ? View.VISIBLE : View.GONE);
            double owed = 0;
            if (list != null) {
                for (PartyStat s : list) {
                    owed += s.outstanding;
                }
            }
            b.tvHeader.setVisibility(owed > 0 ? View.VISIBLE : View.GONE);
            b.tvHeader.setText(getString(customers ? R.string.total_receivable : R.string.total_payable,
                    MoneyUtil.format(owed, currency)));
        });
        b.fabAdd.setOnClickListener(v -> PartyDialogs.editParty(this, type, null, null));
    }
}
