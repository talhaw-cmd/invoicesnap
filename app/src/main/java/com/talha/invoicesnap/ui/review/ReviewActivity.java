package com.talha.invoicesnap.ui.review;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.ai.ExtractionResult;
import com.talha.invoicesnap.ai.ResultJson;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.CorrectionLog;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.data.InvoiceWithItems;
import com.talha.invoicesnap.data.LineItem;
import com.talha.invoicesnap.databinding.ActivityReviewBinding;
import com.talha.invoicesnap.databinding.ItemReviewLineBinding;
import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.ImageUtil;
import com.talha.invoicesnap.util.MoneyUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Review / edit screen. Used in three ways:
 *  - after a scan (EXTRA_RESULT_JSON + EXTRA_IMAGE_PATH): fields are pre-filled by the AI,
 *    missing ones are flagged, and the user's corrections are logged for the accuracy screen
 *  - manual entry (no extras)
 *  - editing a saved invoice (EXTRA_INVOICE_ID)
 */
public class ReviewActivity extends AppCompatActivity {

    public static final String EXTRA_INVOICE_ID = "invoice_id";
    public static final String EXTRA_RESULT_JSON = "result_json";
    public static final String EXTRA_IMAGE_PATH = "image_path";

    private ActivityReviewBinding b;
    private ReviewViewModel vm;

    private Invoice editing;                 // set in edit mode
    private ExtractionResult ai;             // set after a scan
    private String imagePath;
    private long dateMillis = DateUtil.today();
    private boolean dateChosen;
    private String categoryId;
    private boolean categoryTouched;
    private List<Category> categories = new ArrayList<>();
    private final List<ItemReviewLineBinding> rows = new ArrayList<>();
    private boolean saved;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityReviewBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        vm = new ViewModelProvider(this).get(ReviewViewModel.class);

        b.toolbar.setNavigationOnClickListener(v -> finish());
        PrefsManager prefs = new PrefsManager(this);

        ArrayAdapter<String> currencyAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, PrefsManager.CURRENCIES);
        b.actCurrency.setAdapter(currencyAdapter);
        b.actCurrency.setText(prefs.getCurrency(), false);

        b.etDate.setOnClickListener(v -> pickDate());
        b.btnAddItem.setOnClickListener(v -> addRow(null));
        b.btnSave.setOnClickListener(v -> onSaveClicked());
        b.ivReceipt.setOnClickListener(v -> { /* reserved: full-screen preview */ });

        clearErrorOnEdit(b.tilVendor, b.etVendor);
        clearErrorOnEdit(b.tilTotal, b.etTotal);
        clearErrorOnEdit(b.tilSubtotal, b.etSubtotal);
        clearErrorOnEdit(b.tilTax, b.etTax);
        clearErrorOnEdit(b.tilInvoiceNo, b.etInvoiceNo);

        vm.categories.observe(this, list -> {
            categories = list == null ? new ArrayList<>() : list;
            List<String> names = new ArrayList<>();
            for (Category c : categories) {
                names.add(c.name);
            }
            b.actCategory.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names));
            b.actCategory.setOnItemClickListener((p, v, pos, id) -> {
                categoryId = categories.get(pos).id;
                categoryTouched = true;
            });
            showCategory();
        });

        String invoiceId = getIntent().getStringExtra(EXTRA_INVOICE_ID);
        String json = getIntent().getStringExtra(EXTRA_RESULT_JSON);
        imagePath = getIntent().getStringExtra(EXTRA_IMAGE_PATH);

        if (invoiceId != null) {
            b.toolbar.setTitle(R.string.edit_invoice);
            if (savedInstanceState == null) {
                vm.load(invoiceId, this::fillFromSaved);
            }
        } else if (json != null) {
            b.toolbar.setTitle(R.string.review_invoice);
            ai = ResultJson.fromJson(json);
            if (savedInstanceState == null) {
                fillFromAi(ai);
            }
        } else {
            b.toolbar.setTitle(R.string.new_invoice);
            dateChosen = true;
            showDate();
            if (savedInstanceState == null) {
                addRow(null);
            }
        }
        showImage();
    }

    // ------------------------------------------------------------------ filling

    private void fillFromSaved(InvoiceWithItems full) {
        if (full == null || full.invoice == null) {
            finish();
            return;
        }
        editing = full.invoice;
        imagePath = editing.imagePath;
        b.etVendor.setText(editing.vendorName);
        b.etInvoiceNo.setText(editing.invoiceNo);
        dateMillis = editing.date;
        dateChosen = true;
        showDate();
        b.actCurrency.setText(editing.currency, false);
        b.etSubtotal.setText(editing.subtotal > 0 ? MoneyUtil.plain(editing.subtotal) : "");
        b.etTax.setText(editing.tax > 0 ? MoneyUtil.plain(editing.tax) : "");
        b.etTotal.setText(MoneyUtil.plain(editing.total));
        b.etNotes.setText(editing.notes);
        categoryId = editing.categoryId;
        categoryTouched = true;
        showCategory();
        for (LineItem li : full.items) {
            addRow(li);
        }
        showImage();
    }

    private void fillFromAi(ExtractionResult r) {
        b.etVendor.setText(r.vendor);
        b.etInvoiceNo.setText(r.invoiceNo);
        if (r.dateMillis != null) {
            dateMillis = r.dateMillis;
            dateChosen = true;
        } else {
            dateMillis = DateUtil.today();
            dateChosen = false;
        }
        showDate();
        if (r.currency != null) {
            b.actCurrency.setText(r.currency, false);
        }
        b.etSubtotal.setText(r.subtotal == null ? "" : MoneyUtil.plain(r.subtotal));
        b.etTax.setText(r.tax == null ? "" : MoneyUtil.plain(r.tax));
        b.etTotal.setText(r.total == null ? "" : MoneyUtil.plain(r.total));
        for (ExtractionResult.Item it : r.items) {
            LineItem li = new LineItem();
            li.description = it.description;
            li.qty = it.qty;
            li.unitPrice = it.unitPrice;
            li.amount = it.amount;
            addRow(li);
        }

        // Flag what the AI could not read so the user knows where to look.
        if (isBlank(r.vendor)) {
            b.tilVendor.setError(getString(R.string.not_detected));
        }
        if (r.total == null || r.total <= 0) {
            b.tilTotal.setError(getString(R.string.not_detected));
        }
        if (!dateChosen) {
            b.tilDate.setError(getString(R.string.not_detected));
        }
        showBanner(r);

        java.util.List<String> itemNames = new java.util.ArrayList<>();
        for (com.talha.invoicesnap.ai.ExtractionResult.Item it : r.items) {
            itemNames.add(it.description);
        }
        vm.suggestCategory(r.vendor, r.rawText, itemNames, id -> {
            if (!categoryTouched && id != null) {
                categoryId = id;
                showCategory();
            }
        });
    }

    private void showBanner(ExtractionResult r) {
        int pct = Math.round(r.confidence * 100);
        String text;
        if ("GEMINI".equals(r.source)) {
            text = getString(R.string.banner_gemini, pct);
        } else if ("OFFLINE".equals(r.warning)) {
            text = getString(R.string.banner_offline, pct);
        } else if ("AI_FAILED".equals(r.warning)) {
            text = getString(R.string.banner_ai_failed, pct);
        } else {
            text = getString(R.string.banner_ocr, pct);
        }
        b.tvBanner.setText(text);
        b.bannerCard.setVisibility(View.VISIBLE);
    }

    private void showImage() {
        if (imagePath != null && new File(imagePath).exists()) {
            b.ivReceipt.setVisibility(View.VISIBLE);
            ImageUtil.loadInto(b.ivReceipt, imagePath, 900);
        } else {
            b.ivReceipt.setVisibility(View.GONE);
        }
    }

    private void showDate() {
        b.etDate.setText(dateChosen ? DateUtil.format(dateMillis) : "");
    }

    private void showCategory() {
        if (categories.isEmpty()) {
            return;
        }
        String id = categoryId == null ? Category.OTHER_ID : categoryId;
        for (Category c : categories) {
            if (c.id.equals(id)) {
                b.actCategory.setText(c.name, false);
                categoryId = c.id;
                return;
            }
        }
    }

    private void pickDate() {
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setSelection(DateUtil.toPicker(dateMillis))
                .build();
        picker.addOnPositiveButtonClickListener(sel -> {
            dateMillis = DateUtil.fromPicker(sel);
            dateChosen = true;
            b.tilDate.setError(null);
            showDate();
        });
        picker.show(getSupportFragmentManager(), "date");
    }

    // ------------------------------------------------------------------ line items

    private void addRow(@Nullable LineItem li) {
        ItemReviewLineBinding row = ItemReviewLineBinding.inflate(getLayoutInflater(), b.itemsContainer, false);
        if (li != null) {
            row.etDesc.setText(li.description);
            row.etQty.setText(trim(li.qty));
            row.etPrice.setText(li.unitPrice > 0 ? MoneyUtil.plain(li.unitPrice) : "");
            row.etAmount.setText(li.amount > 0 ? MoneyUtil.plain(li.amount) : "");
        } else {
            row.etQty.setText("1");
        }
        TextWatcher recalc = new SimpleWatcher(() -> {
            double q = MoneyUtil.parse(text(row.etQty.getText()));
            double p = MoneyUtil.parse(text(row.etPrice.getText()));
            if (q > 0 && p > 0 && (row.etPrice.hasFocus() || row.etQty.hasFocus())) {
                row.etAmount.setText(MoneyUtil.plain(q * p));
            }
        });
        row.etQty.addTextChangedListener(recalc);
        row.etPrice.addTextChangedListener(recalc);
        row.btnRemove.setOnClickListener(v -> {
            b.itemsContainer.removeView(row.getRoot());
            rows.remove(row);
        });
        rows.add(row);
        b.itemsContainer.addView(row.getRoot());
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    private List<LineItem> collectItems() {
        List<LineItem> out = new ArrayList<>();
        for (ItemReviewLineBinding r : rows) {
            String desc = text(r.etDesc.getText());
            double qty = MoneyUtil.parse(text(r.etQty.getText()));
            double price = MoneyUtil.parse(text(r.etPrice.getText()));
            double amount = MoneyUtil.parse(text(r.etAmount.getText()));
            if (qty <= 0) {
                qty = 1;
            }
            if (amount <= 0 && price > 0) {
                amount = qty * price;
            }
            if (desc.isEmpty() && amount <= 0) {
                continue;
            }
            LineItem li = new LineItem();
            li.description = desc;
            li.qty = qty;
            li.unitPrice = price;
            li.amount = amount;
            out.add(li);
        }
        return out;
    }

    // ------------------------------------------------------------------ saving

    private void onSaveClicked() {
        String vendor = text(b.etVendor.getText());
        double total = MoneyUtil.parse(text(b.etTotal.getText()));
        boolean ok = true;
        if (vendor.isEmpty()) {
            b.tilVendor.setError(getString(R.string.err_vendor_required));
            ok = false;
        }
        if (total <= 0) {
            b.tilTotal.setError(getString(R.string.err_total_required));
            ok = false;
        }
        if (!dateChosen) {
            b.tilDate.setError(getString(R.string.err_date_required));
            ok = false;
        }
        if (!ok) {
            return;
        }

        double sub = MoneyUtil.parse(text(b.etSubtotal.getText()));
        double tax = MoneyUtil.parse(text(b.etTax.getText()));
        if (sub > 0 && Math.abs(sub + tax - total) > 1.0) {
            ask(getString(R.string.warn_mismatch), () -> checkDuplicate(vendor, total));
        } else {
            checkDuplicate(vendor, total);
        }
    }

    private void checkDuplicate(String vendor, double total) {
        String exclude = editing == null ? null : editing.id;
        vm.findDuplicate(vendor, total, dateMillis, exclude, dup -> {
            if (dup != null) {
                ask(getString(R.string.warn_duplicate, DateUtil.format(dup.date)), this::doSave);
            } else {
                doSave();
            }
        });
    }

    private void ask(String message, Runnable onYes) {
        new MaterialAlertDialogBuilder(this)
                .setMessage(message)
                .setNegativeButton(R.string.go_back, null)
                .setPositiveButton(R.string.save_anyway, (d, w) -> onYes.run())
                .show();
    }

    private void doSave() {
        b.btnSave.setEnabled(false);
        Invoice inv = editing != null ? editing : new Invoice();
        String oldVendor = inv.vendorName;
        inv.vendorName = text(b.etVendor.getText());
        if (editing != null && (oldVendor == null ? !inv.vendorName.isEmpty() : !oldVendor.equalsIgnoreCase(inv.vendorName))) {
            inv.partyId = null; // vendor changed: link to the right supplier on save
        }
        inv.invoiceNo = text(b.etInvoiceNo.getText());
        inv.date = dateMillis;
        inv.subtotal = MoneyUtil.parse(text(b.etSubtotal.getText()));
        inv.tax = MoneyUtil.parse(text(b.etTax.getText()));
        inv.total = MoneyUtil.parse(text(b.etTotal.getText()));
        inv.currency = text(b.actCurrency.getText()).isEmpty() ? "PKR" : text(b.actCurrency.getText());
        inv.categoryId = categoryId == null ? Category.OTHER_ID : categoryId;
        inv.notes = text(b.etNotes.getText());
        List<CorrectionLog> logs = null;
        if (editing == null) {
            inv.imagePath = imagePath;
            if (ai != null) {
                inv.extractionSource = "GEMINI".equals(ai.source) ? Invoice.SOURCE_GEMINI : Invoice.SOURCE_OCR;
                inv.confidence = ai.confidence;
                logs = buildCorrections(inv);
            } else {
                inv.extractionSource = Invoice.SOURCE_MANUAL;
            }
        }

        vm.save(inv, collectItems(), logs, ok -> {
            if (Boolean.TRUE.equals(ok)) {
                saved = true;
                android.widget.Toast.makeText(this, R.string.invoice_saved, android.widget.Toast.LENGTH_SHORT).show();
                finish();
            } else {
                b.btnSave.setEnabled(true);
                Snackbar.make(b.getRoot(), R.string.save_failed, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    /** Compares what the AI extracted with what the user finally saved, field by field. */
    private List<CorrectionLog> buildCorrections(Invoice inv) {
        List<CorrectionLog> logs = new ArrayList<>();
        String src = ai.source;
        addLog(logs, "vendor", ai.vendor, inv.vendorName, src);
        addLog(logs, "invoiceNo", ai.invoiceNo, inv.invoiceNo, src);
        String aiDate = ai.dateMillis == null ? null : DateUtil.formatIso(ai.dateMillis);
        addLog(logs, "date", aiDate, DateUtil.formatIso(inv.date), src);
        addNumLog(logs, "subtotal", ai.subtotal, inv.subtotal, src);
        addNumLog(logs, "tax", ai.tax, inv.tax, src);
        addNumLog(logs, "total", ai.total, inv.total, src);
        return logs;
    }

    private void addLog(List<CorrectionLog> logs, String field, String aiVal, String finalVal, String source) {
        String a = aiVal == null ? "" : aiVal.trim();
        String f = finalVal == null ? "" : finalVal.trim();
        if (a.isEmpty() && f.isEmpty()) {
            return; // nothing to judge: the invoice has no such field
        }
        CorrectionLog l = new CorrectionLog();
        l.field = field;
        l.aiValue = a;
        l.userValue = f;
        l.correct = a.equalsIgnoreCase(f);
        l.source = source;
        logs.add(l);
    }

    private void addNumLog(List<CorrectionLog> logs, String field, Double aiVal, double finalVal, String source) {
        if (aiVal == null && finalVal <= 0) {
            return;
        }
        CorrectionLog l = new CorrectionLog();
        l.field = field;
        l.aiValue = aiVal == null ? "" : MoneyUtil.plain(aiVal);
        l.userValue = finalVal <= 0 ? "" : MoneyUtil.plain(finalVal);
        l.correct = aiVal != null && Math.abs(aiVal - finalVal) < 0.01;
        l.source = source;
        logs.add(l);
    }

    // ------------------------------------------------------------------ misc

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static String text(CharSequence cs) {
        return cs == null ? "" : cs.toString().trim();
    }

    private static void clearErrorOnEdit(TextInputLayout til, android.widget.EditText et) {
        et.addTextChangedListener(new SimpleWatcher(() -> til.setError(null)));
    }

    @Override
    protected void onDestroy() {
        // A scanned photo that was never saved should not stay on the phone.
        if (!saved && isFinishing() && editing == null && imagePath != null) {
            //noinspection ResultOfMethodCallIgnored
            new File(imagePath).delete();
        }
        super.onDestroy();
    }

    private static class SimpleWatcher implements TextWatcher {
        private final Runnable action;

        SimpleWatcher(Runnable action) {
            this.action = action;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }

        @Override
        public void afterTextChanged(Editable s) {
            action.run();
        }
    }
}
