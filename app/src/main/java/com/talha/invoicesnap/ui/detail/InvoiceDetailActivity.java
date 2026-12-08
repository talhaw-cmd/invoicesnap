package com.talha.invoicesnap.ui.detail;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.BizRepository;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.Payment;
import com.talha.invoicesnap.ui.parties.PartyDialogs;
import com.talha.invoicesnap.ui.sales.SalesInvoiceActivity;
import com.talha.invoicesnap.util.InvoicePdf;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.data.LineItem;
import com.talha.invoicesnap.databinding.ActivityDetailBinding;
import com.talha.invoicesnap.databinding.ItemDetailLineBinding;
import com.talha.invoicesnap.ui.common.CategoryUi;
import com.talha.invoicesnap.ui.review.ReviewActivity;
import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.ExportUtil;
import com.talha.invoicesnap.util.ImageUtil;
import com.talha.invoicesnap.util.MoneyUtil;
import com.talha.invoicesnap.util.UiText;

import java.io.File;
import java.util.List;
import java.util.Map;

public class InvoiceDetailActivity extends AppCompatActivity {

    public static final String EXTRA_ID = "invoice_id";

    private ActivityDetailBinding b;
    private DetailViewModel vm;
    private String id;
    private Invoice current;
    private Map<String, Category> categories = new java.util.HashMap<>();
    private boolean deleting;
    private List<LineItem> currentItems = new java.util.ArrayList<>();
    private BizRepository biz;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityDetailBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        vm = new ViewModelProvider(this).get(DetailViewModel.class);
        biz = BizRepository.get(this);

        id = getIntent().getStringExtra(EXTRA_ID);
        if (id == null) {
            finish();
            return;
        }

        b.toolbar.setNavigationOnClickListener(v -> finish());
        b.toolbar.inflateMenu(R.menu.menu_detail);
        b.toolbar.setOnMenuItemClickListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.action_edit) {
                Class<?> target = current != null && Invoice.TYPE_SALES.equals(current.type)
                        ? SalesInvoiceActivity.class : ReviewActivity.class;
                startActivity(new Intent(this, target).putExtra(ReviewActivity.EXTRA_INVOICE_ID, id));
            } else if (itemId == R.id.action_delete) {
                confirmDelete();
            }
            return true;
        });

        vm.categories.observe(this, list -> {
            categories = CategoryUi.byId(list);
            bind();
        });
        vm.invoice(id).observe(this, inv -> {
            if (inv == null) {
                if (!deleting) {
                    finish(); // deleted elsewhere
                }
                return;
            }
            current = inv;
            bind();
        });
        vm.items(id).observe(this, items -> {
            currentItems = items == null ? new java.util.ArrayList<>() : items;
            bindItems(items);
        });
        biz.observeInvoicePayments(id).observe(this, this::bindPayments);
        b.btnShare.setOnClickListener(v -> share());
        b.btnPdf.setOnClickListener(v -> sharePdf());
        b.btnPay.setOnClickListener(v -> {
            if (current != null) {
                PartyDialogs.recordPayment(this, id, current.outstanding(), current.currency);
            }
        });
        b.btnDue.setOnClickListener(v -> pickDueDate());
        b.btnUnpaid.setOnClickListener(v -> biz.markUnpaid(id, null));

        b.ivReceipt.setOnClickListener(v -> openImage());
    }

    private void bind() {
        if (current == null) {
            return;
        }
        Invoice i = current;
        String party = i.vendorName == null || i.vendorName.isEmpty() ? getString(R.string.unknown_vendor) : i.vendorName;
        b.tvVendor.setText(party);
        b.tvPartyInitial.setText(party.substring(0, 1).toUpperCase(java.util.Locale.getDefault()));
        b.tvPartyLabel.setText(Invoice.TYPE_SALES.equals(i.type) ? R.string.lbl_party_sale : R.string.lbl_party_purchase);
        b.tvTotal.setText(UiText.amount(this, MoneyUtil.format(i.total, i.currency)));
        b.tvGrandTotal.setText(MoneyUtil.format(i.total, i.currency));
        b.chipCategory.setText(CategoryUi.name(categories, i.categoryId));
        b.chipCategory.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(
                (CategoryUi.color(categories, i.categoryId) & 0x00FFFFFF) | 0x33000000));
        b.tvDate.setText(DateUtil.format(i.date));
        b.tvInvoiceNo.setText(i.invoiceNo == null || i.invoiceNo.isEmpty()
                ? getString(R.string.invoice_no_none) : i.invoiceNo);
        b.rowSubtotal.setVisibility(i.subtotal > 0 ? View.VISIBLE : View.GONE);
        b.tvSubtotal.setText(MoneyUtil.format(i.subtotal, i.currency));
        b.rowTax.setVisibility(i.tax > 0 ? View.VISIBLE : View.GONE);
        b.tvTax.setText(MoneyUtil.format(i.tax, i.currency));
        b.tvSource.setText(sourceText(i));
        bindPaymentCard(i);
        b.tvNotes.setVisibility(i.notes == null || i.notes.isEmpty() ? View.GONE : View.VISIBLE);
        b.tvNotes.setText(getString(R.string.notes_fmt, i.notes));

        if (i.imagePath != null && new File(i.imagePath).exists()) {
            b.ivReceipt.setVisibility(View.VISIBLE);
            ImageUtil.loadInto(b.ivReceipt, i.imagePath, 1000);
        } else {
            b.ivReceipt.setVisibility(View.GONE);
        }
    }


    private void bindPaymentCard(Invoice i) {
        boolean sale = Invoice.TYPE_SALES.equals(i.type);
        int statusRes = Invoice.STATUS_PAID.equals(i.status) ? R.string.status_paid
                : Invoice.STATUS_PARTIAL.equals(i.status) ? R.string.status_partial : R.string.status_unpaid;
        b.chipStatus.setText(getString(statusRes));
        int tone = Invoice.STATUS_PAID.equals(i.status) ? R.color.success
                : Invoice.STATUS_PARTIAL.equals(i.status) ? R.color.warning : R.color.error;
        int toneBg = Invoice.STATUS_PAID.equals(i.status) ? R.color.success_container
                : Invoice.STATUS_PARTIAL.equals(i.status) ? R.color.warning_container : R.color.error_container;
        b.chipStatus.setTextColor(getColor(tone));
        b.chipStatus.setChipStrokeColor(android.content.res.ColorStateList.valueOf(getColor(tone)));
        b.chipStatus.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(getColor(toneBg)));
        double out = i.outstanding();
        if (Invoice.STATUS_PAID.equals(i.status)) {
            b.tvPaid.setText(R.string.fully_paid);
        } else {
            b.tvPaid.setText(getString(R.string.paid_of_fmt, MoneyUtil.format(i.paidAmount, i.currency),
                    MoneyUtil.format(i.total, i.currency), MoneyUtil.format(out, i.currency)));
        }
        if (i.dueDate > 0) {
            boolean overdue = out > 0 && i.dueDate < DateUtil.today();
            b.tvDue.setText(DateUtil.format(i.dueDate));
            b.tvDue.setTextColor(getColor(overdue ? R.color.error : R.color.on_surface));
        } else {
            b.tvDue.setText(R.string.no_due_date);
            b.tvDue.setTextColor(getColor(R.color.on_surface_variant));
        }
        b.btnPay.setVisibility(out > 0 ? View.VISIBLE : View.GONE);
        b.btnUnpaid.setVisibility(Invoice.STATUS_PAID.equals(i.status) && i.paidAmount == 0 ? View.VISIBLE : View.GONE);
    }

    private void bindPayments(List<Payment> list) {
        b.paymentsContainer.removeAllViews();
        if (list == null) {
            return;
        }
        String cur = current == null ? "" : current.currency;
        for (Payment p : list) {
            android.widget.TextView tv = new android.widget.TextView(this);
            tv.setText(getString(R.string.payment_row_fmt, DateUtil.format(p.date), MoneyUtil.format(p.amount, cur),
                    p.note == null || p.note.isEmpty() ? "" : " · " + p.note));
            tv.setTextAppearance(R.style.Text_Body);
            tv.setPadding(0, UiText.dp(this, 6), 0, 0);
            b.paymentsContainer.addView(tv);
        }
    }

    private void pickDueDate() {
        if (current == null) {
            return;
        }
        java.util.Calendar c = java.util.Calendar.getInstance();
        if (current.dueDate > 0) {
            c.setTimeInMillis(current.dueDate);
        }
        android.app.DatePickerDialog d = new android.app.DatePickerDialog(this, (view, y, m, day) ->
                biz.setDueDate(id, DateUtil.noon(y, m + 1, day), null),
                c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH));
        d.setButton(android.content.DialogInterface.BUTTON_NEUTRAL, getString(R.string.clear_due_date),
                (dlg, w) -> biz.setDueDate(id, 0, null));
        d.show();
    }

    private void sharePdf() {
        if (current == null) {
            return;
        }
        try {
            File f = InvoicePdf.create(this, current, currentItems, current.vendorName);
            ExportUtil.share(this, f, "application/pdf");
        } catch (Exception e) {
            android.widget.Toast.makeText(this, R.string.export_failed, android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private String sourceText(Invoice i) {
        if (Invoice.SOURCE_GEMINI.equals(i.extractionSource)) {
            return getString(R.string.source_line_gemini, Math.round(i.confidence * 100));
        }
        if (Invoice.SOURCE_OCR.equals(i.extractionSource)) {
            return getString(R.string.source_line_ocr, Math.round(i.confidence * 100));
        }
        return getString(R.string.source_line_manual);
    }

    private void bindItems(List<LineItem> items) {
        b.itemsContainer.removeAllViews();
        boolean has = items != null && !items.isEmpty();
        b.itemsHead.setVisibility(has ? View.VISIBLE : View.GONE);
        if (!has) {
            return;
        }
        String cur = current == null ? "" : current.currency;
        for (LineItem li : items) {
            ItemDetailLineBinding row = ItemDetailLineBinding.inflate(LayoutInflater.from(this), b.itemsContainer, false);
            row.tvDesc.setText(li.description == null || li.description.isEmpty() ? "-" : li.description);
            row.tvQty.setText(getString(R.string.unit_price_fmt, MoneyUtil.format(li.unitPrice, cur)));
            row.tvQtyCol.setText(trim(li.qty));
            row.tvAmount.setText(MoneyUtil.format(li.amount, cur));
            b.itemsContainer.addView(row.getRoot());
        }
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    private void share() {
        if (current == null) {
            return;
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, ExportUtil.summaryText(current, CategoryUi.name(categories, current.categoryId)));
        startActivity(Intent.createChooser(send, null));
    }

    private void openImage() {
        if (current == null || current.imagePath == null) {
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", new File(current.imagePath));
            Intent view = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "image/jpeg")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(view);
        } catch (Exception ignored) {
            // no image viewer installed
        }
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.action_delete)
                .setMessage(R.string.delete_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.action_delete, (d, w) -> {
                    if (current == null) {
                        return;
                    }
                    deleting = true;
                    Invoice inv = current;
                    vm.delete(inv, items -> {
                        if (inv.imagePath != null) {
                            //noinspection ResultOfMethodCallIgnored
                            new File(inv.imagePath).delete();
                        }
                        android.widget.Toast.makeText(this, R.string.invoice_deleted, android.widget.Toast.LENGTH_SHORT).show();
                        finish();
                    });
                })
                .show();
    }
}
