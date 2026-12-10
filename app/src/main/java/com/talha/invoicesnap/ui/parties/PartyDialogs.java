package com.talha.invoicesnap.ui.parties;

import android.app.Activity;
import android.widget.Toast;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.BizRepository;
import com.talha.invoicesnap.data.Party;
import com.talha.invoicesnap.databinding.DialogPartyBinding;
import com.talha.invoicesnap.databinding.DialogPaymentBinding;
import com.talha.invoicesnap.util.MoneyUtil;

/** Add/edit party and record-payment dialogs shared by several screens. */
public final class PartyDialogs {

    public interface Done {
        void onSaved(Party party);
    }

    private PartyDialogs() {
    }

    /** {@code existing} null creates a new party of {@code type}. */
    public static void editParty(Activity a, String type, Party existing, Done done) {
        DialogPartyBinding d = DialogPartyBinding.inflate(a.getLayoutInflater());
        if (existing != null) {
            d.etName.setText(existing.name);
            d.etPhone.setText(existing.phone);
            d.etAddress.setText(existing.address);
        }
        new MaterialAlertDialogBuilder(a)
                .setTitle(existing == null
                        ? (Party.CUSTOMER.equals(type) ? R.string.add_customer : R.string.add_supplier)
                        : R.string.edit_party)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (dlg, w) -> {
                    String name = d.etName.getText() == null ? "" : d.etName.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(a, R.string.party_name_required, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Party p = existing == null ? new Party() : existing;
                    p.type = existing == null ? type : existing.type;
                    p.name = name;
                    p.phone = text(d.etPhone);
                    p.address = text(d.etAddress);
                    BizRepository.get(a).saveParty(p, ok -> {
                        if (done != null) {
                            done.onSaved(p);
                        }
                    });
                })
                .show();
    }

    private static String text(com.google.android.material.textfield.TextInputEditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }

    public static void recordPayment(Activity a, String invoiceId, double outstanding, String currency) {
        DialogPaymentBinding d = DialogPaymentBinding.inflate(a.getLayoutInflater());
        d.tvOwed.setText(a.getString(R.string.payment_outstanding, MoneyUtil.format(outstanding, currency)));
        d.etAmount.setText(MoneyUtil.plain(outstanding));
        new MaterialAlertDialogBuilder(a)
                .setTitle(R.string.record_payment)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (dlg, w) -> {
                    double amt = MoneyUtil.parse(d.etAmount.getText() == null ? "" : d.etAmount.getText().toString());
                    String note = d.etNote.getText() == null ? "" : d.etNote.getText().toString().trim();
                    BizRepository.get(a).recordPayment(invoiceId, amt, note, ok ->
                            Toast.makeText(a, Boolean.TRUE.equals(ok) ? R.string.payment_saved : R.string.payment_invalid,
                                    Toast.LENGTH_SHORT).show());
                })
                .show();
    }
}
