package com.talha.invoicesnap.ui.parties;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.BizRepository;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.data.Party;
import com.talha.invoicesnap.data.Payment;
import com.talha.invoicesnap.databinding.ActivityListBinding;
import com.talha.invoicesnap.ui.common.RowAdapter;
import com.talha.invoicesnap.ui.detail.InvoiceDetailActivity;
import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.MoneyUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One customer or supplier with their ledger (invoices and payments, newest first). */
public class PartyDetailActivity extends AppCompatActivity {

    public static final String EXTRA_ID = "party_id";

    private static class Entry {
        long date;
        long created;
        Invoice invoice;
        Payment payment;
    }

    private ActivityListBinding b;
    private BizRepository biz;
    private String id;
    private Party party;
    private List<Invoice> invoices = new ArrayList<>();
    private List<Payment> payments = new ArrayList<>();
    private RowAdapter<Entry> adapter;
    private String currency;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityListBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        id = getIntent().getStringExtra(EXTRA_ID);
        if (id == null) {
            finish();
            return;
        }
        biz = BizRepository.get(this);
        currency = new PrefsManager(this).getCurrency();
        b.fabAdd.setVisibility(View.GONE);
        b.tvEmpty.setText(R.string.ledger_empty);
        b.toolbar.setNavigationOnClickListener(v -> finish());
        b.toolbar.getMenu().add(0, 1, 0, R.string.call).setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM);
        b.toolbar.getMenu().add(0, 2, 1, R.string.edit_party);
        b.toolbar.getMenu().add(0, 3, 2, R.string.action_delete);
        b.toolbar.setOnMenuItemClickListener(item -> {
            if (party == null) {
                return true;
            }
            if (item.getItemId() == 1) {
                if (party.phone != null && !party.phone.isEmpty()) {
                    startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(party.phone))));
                } else {
                    Toast.makeText(this, R.string.no_phone, Toast.LENGTH_SHORT).show();
                }
            } else if (item.getItemId() == 2) {
                PartyDialogs.editParty(this, party.type, party, null);
            } else {
                confirmDelete();
            }
            return true;
        });

        adapter = new RowAdapter<>((e, title, sub, right, rightSub, row) -> {
            if (e.invoice != null) {
                Invoice i = e.invoice;
                boolean sale = Invoice.TYPE_SALES.equals(i.type);
                title.setText(getString(sale ? R.string.type_sales : R.string.type_purchase)
                        + (i.invoiceNo == null || i.invoiceNo.isEmpty() ? "" : " #" + i.invoiceNo));
                sub.setText(DateUtil.format(i.date));
                right.setText(MoneyUtil.format(i.total, i.currency));
                rightSub.setText(Invoice.STATUS_PAID.equals(i.status) ? R.string.status_paid
                        : Invoice.STATUS_PARTIAL.equals(i.status) ? R.string.status_partial : R.string.status_unpaid);
                row.setOnClickListener(v -> startActivity(new Intent(this, InvoiceDetailActivity.class)
                        .putExtra(InvoiceDetailActivity.EXTRA_ID, i.id)));
            } else {
                Payment p = e.payment;
                title.setText(R.string.payment);
                sub.setText(DateUtil.format(p.date) + (p.note == null || p.note.isEmpty() ? "" : " · " + p.note));
                right.setText("- " + MoneyUtil.format(p.amount, currency));
                right.setTextColor(getColor(R.color.success));
                rightSub.setVisibility(View.GONE);
            }
        });
        b.rv.setLayoutManager(new LinearLayoutManager(this));
        b.rv.setAdapter(adapter);

        biz.observeParty(id).observe(this, p -> {
            if (p == null) {
                finish();
                return;
            }
            party = p;
            b.toolbar.setTitle(p.name);
            refresh();
        });
        biz.observePartyInvoices(id).observe(this, list -> {
            invoices = list == null ? new ArrayList<>() : list;
            refresh();
        });
        biz.observePartyPayments(id).observe(this, list -> {
            payments = list == null ? new ArrayList<>() : list;
            refresh();
        });
    }

    private void refresh() {
        double owed = 0;
        double total = 0;
        for (Invoice i : invoices) {
            owed += i.outstanding();
            total += i.total;
        }
        StringBuilder h = new StringBuilder();
        if (party != null) {
            if (party.phone != null && !party.phone.isEmpty()) {
                h.append(party.phone).append('\n');
            }
            if (party.address != null && !party.address.isEmpty()) {
                h.append(party.address).append('\n');
            }
        }
        h.append(getString(R.string.ledger_summary, MoneyUtil.format(total, currency), MoneyUtil.format(owed, currency)));
        b.tvHeader.setVisibility(View.VISIBLE);
        b.tvHeader.setText(h);

        List<Entry> entries = new ArrayList<>();
        for (Invoice i : invoices) {
            Entry e = new Entry();
            e.date = i.date;
            e.created = i.createdAt;
            e.invoice = i;
            entries.add(e);
        }
        for (Payment p : payments) {
            Entry e = new Entry();
            e.date = p.date;
            e.created = p.createdAt;
            e.payment = p;
            entries.add(e);
        }
        Collections.sort(entries, (x, y) -> x.date != y.date ? Long.compare(y.date, x.date) : Long.compare(y.created, x.created));
        adapter.setItems(entries);
        b.tvEmpty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.action_delete)
                .setMessage(R.string.delete_party_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.action_delete, (d, w) -> biz.deleteParty(id, ok -> {
                    if (!Boolean.TRUE.equals(ok)) {
                        Toast.makeText(this, R.string.party_has_invoices, Toast.LENGTH_LONG).show();
                    }
                }))
                .show();
    }
}
