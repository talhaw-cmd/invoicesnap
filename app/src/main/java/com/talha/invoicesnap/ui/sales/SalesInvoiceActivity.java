package com.talha.invoicesnap.ui.sales;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.text.InputType;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.data.BizRepository;
import com.talha.invoicesnap.data.Category;
import com.talha.invoicesnap.data.Invoice;
import com.talha.invoicesnap.data.InvoiceWithItems;
import com.talha.invoicesnap.data.LineItem;
import com.talha.invoicesnap.data.Party;
import com.talha.invoicesnap.data.Product;
import com.talha.invoicesnap.data.ProductStock;
import com.talha.invoicesnap.databinding.ActivitySalesBinding;
import com.talha.invoicesnap.databinding.ItemSalesLineBinding;
import com.talha.invoicesnap.ui.common.DropdownAdapter;
import com.talha.invoicesnap.ui.review.ReviewActivity;
import com.talha.invoicesnap.util.BarcodeHelper;
import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.MoneyUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Creates or edits a sales invoice: customer, items from inventory, tax, due date and payment status. */
public class SalesInvoiceActivity extends AppCompatActivity {

    private ActivitySalesBinding b;
    private PrefsManager prefs;
    private Invoice editing;
    private long dateMillis = DateUtil.today();
    private long dueMillis;
    private final List<ItemSalesLineBinding> rows = new ArrayList<>();
    private List<ProductStock> products = new ArrayList<>();
    /** Dropdown labels: one per product, then "Other item". */
    private final List<String> productLabels = new ArrayList<>();
    private DropdownAdapter productAdapter;
    private final List<Party> customers = new ArrayList<>();
    private final List<String> customerLabels = new ArrayList<>();
    private DropdownAdapter customerAdapter;
    private String walkIn;
    private boolean updating;
    /** Draft prepared by the chat assistant (JSON), or null. */
    public static final String EXTRA_DRAFT = "draft_json";
    private String draftJson;
    private boolean draftApplied;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivitySalesBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        prefs = new PrefsManager(this);
        draftJson = getIntent().getStringExtra(EXTRA_DRAFT);
        b.toolbar.setNavigationOnClickListener(v -> finish());

        walkIn = getString(R.string.walk_in);
        productAdapter = new DropdownAdapter(this, productLabels);
        customerAdapter = new DropdownAdapter(this, customerLabels);
        b.actCustomer.setAdapter(customerAdapter);
        b.actCustomer.setText(walkIn, false);
        b.actCustomer.setOnItemClickListener((parent, v, pos, id) -> onCustomerPicked(pos));
        b.etDate.setText(DateUtil.format(dateMillis));
        b.etDate.setOnClickListener(v -> pickDate(false));
        b.etDue.setOnClickListener(v -> pickDate(true));
        b.etInvoiceNo.setText("S-" + new SimpleDateFormat("yyMMdd-HHmm", Locale.US).format(new Date()));
        float rate = prefs.getTaxRate();
        b.etTaxRate.setText(rate > 0 ? MoneyUtil.plain(rate) : "");
        b.etTaxRate.addTextChangedListener(new Watcher(this::recalc));

        b.statusGroup.setOnCheckedStateChangeListener((g, ids) ->
                b.tilReceived.setVisibility(ids.contains(R.id.chipPartial) ? View.VISIBLE : View.GONE));
        b.btnAddItem.setOnClickListener(v -> addRow(null, 1));
        b.btnScanItem.setOnClickListener(v -> BarcodeHelper.scan(this, code ->
                BizRepository.get(this).findByBarcode(code, p -> {
                    if (p == null) {
                        Toast.makeText(this, R.string.no_product_for_barcode, Toast.LENGTH_LONG).show();
                    } else {
                        addRowForProduct(p);
                    }
                })));
        b.btnSave.setOnClickListener(v -> save());

        BizRepository biz = BizRepository.get(this);
        biz.getProducts(list -> {
            products = list == null ? new ArrayList<>() : list;
            rebuildProductLabels();
            refreshInfo();
            applyDraft();
        });
        loadCustomers();

        String id = getIntent().getStringExtra(ReviewActivity.EXTRA_INVOICE_ID);
        if (id != null) {
            b.toolbar.setTitle(R.string.edit_sale);
            AppRepository.get(this).getFull(id, full -> {
                if (full != null) {
                    load(full);
                }
            });
        } else if (draftJson == null) {
            addRow(null, 1);
            recalc();
        }
    }

    // ------------------------------------------------------------ customers

    private void loadCustomers() {
        BizRepository.get(this).getParties(Party.CUSTOMER, list -> {
            customers.clear();
            if (list != null) {
                customers.addAll(list);
            }
            customerLabels.clear();
            customerLabels.add(walkIn);
            for (Party p : customers) {
                customerLabels.add(p.name);
            }
            customerLabels.add(getString(R.string.add_new_customer));
            customerAdapter.notifyDataSetChanged();
        });
    }

    private void onCustomerPicked(int pos) {
        if (pos == 0) {
            b.actCustomer.setText(walkIn, false);
        } else if (pos == customerLabels.size() - 1) {
            b.actCustomer.setText(walkIn, false);
            askNewCustomer();
        } else {
            b.actCustomer.setText(customerLabels.get(pos), false);
        }
    }

    private void askNewCustomer() {
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(60, 20, 60, 0);
        android.widget.EditText name = new android.widget.EditText(this);
        name.setHint(R.string.customer_name_hint);
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        android.widget.EditText phone = new android.widget.EditText(this);
        phone.setHint(R.string.customer_phone_optional);
        phone.setInputType(InputType.TYPE_CLASS_PHONE);
        box.addView(name);
        box.addView(phone);
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.new_customer_title)
                .setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty()) {
                        return;
                    }
                    Party p = new Party();
                    p.type = Party.CUSTOMER;
                    p.name = n;
                    p.phone = phone.getText().toString().trim();
                    BizRepository.get(this).saveParty(p, ok -> {
                        loadCustomers();
                        b.actCustomer.setText(n, false);
                    });
                })
                .show();
    }

    // --------------------------------------------------------------- products

    private void rebuildProductLabels() {
        String cur = prefs.getCurrency();
        productLabels.clear();
        for (ProductStock ps : products) {
            Product p = ps.product;
            StringBuilder sb = new StringBuilder(p.name == null ? "" : p.name);
            if (p.sellingPrice > 0) {
                sb.append("  •  ").append(MoneyUtil.format(p.sellingPrice, cur));
            }
            sb.append("  •  ").append(ps.stock <= 0 ? getString(R.string.out_of_stock_tag)
                    : trim(ps.stock) + " " + unitOf(p));
            productLabels.add(sb.toString());
        }
        productLabels.add(getString(R.string.other_item));
        productAdapter.notifyDataSetChanged();
    }

    private static String unitOf(Product p) {
        return p.unit == null || p.unit.isEmpty() ? "pcs" : p.unit;
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.1f", v);
    }

    /** Selects an inventory product in a row: its name, selling price and stock come from the inventory. */
    private void bindProduct(ItemSalesLineBinding row, Product p) {
        row.getRoot().setTag(p);
        row.actItem.setInputType(InputType.TYPE_NULL);
        row.tilItem.setHint(getString(R.string.pick_product));
        row.actItem.setText(p.name, false);
        row.etPrice.setText(p.sellingPrice > 0 ? MoneyUtil.plain(p.sellingPrice) : "");
        refreshInfo();
    }

    /** "Other item": the user types the name and price by hand. */
    private void makeCustom(ItemSalesLineBinding row, String name) {
        row.getRoot().setTag(null);
        row.actItem.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        row.tilItem.setHint(getString(R.string.type_item_name));
        row.actItem.setText(name, false);
        row.actItem.requestFocus();
        refreshInfo();
    }

    /** Shows stock under each product row and warns when the quantities on this invoice exceed it. */
    private void refreshInfo() {
        java.util.Map<String, Double> wanted = new java.util.HashMap<>();
        for (ItemSalesLineBinding r : rows) {
            Product p = (Product) r.getRoot().getTag();
            if (p != null) {
                double q = MoneyUtil.parse(text(r.etQty));
                Double cur = wanted.get(p.id);
                wanted.put(p.id, (cur == null ? 0 : cur) + (q <= 0 ? 1 : q));
            }
        }
        for (ItemSalesLineBinding r : rows) {
            Product p = (Product) r.getRoot().getTag();
            ProductStock ps = p == null ? null : findStock(p.id);
            if (ps == null) {
                r.tvInfo.setVisibility(View.GONE);
                continue;
            }
            boolean short_ = wanted.get(p.id) > ps.stock;
            r.tvInfo.setVisibility(View.VISIBLE);
            r.tvInfo.setText(short_
                    ? getString(R.string.only_stock_fmt, trim(Math.max(0, ps.stock)), unitOf(p))
                    : getString(R.string.in_stock_fmt, trim(ps.stock), unitOf(p)));
            r.tvInfo.setTextColor(androidx.core.content.ContextCompat.getColor(this,
                    short_ ? R.color.error : R.color.on_surface_variant));
        }
    }

    /** Fills customer and items from the chat assistant's draft; the user still checks and saves. */
    private void applyDraft() {
        if (draftJson == null || draftApplied) {
            return;
        }
        draftApplied = true;
        try {
            org.json.JSONObject o = new org.json.JSONObject(draftJson);
            String customer = o.isNull("customer") ? "" : o.optString("customer", "").trim();
            if (!customer.isEmpty()) {
                String shown = customer;
                for (Party cp : customers) {
                    if (cp.name != null && cp.name.equalsIgnoreCase(customer)) {
                        shown = cp.name;
                    }
                }
                b.actCustomer.setText(shown, false);
            }
            org.json.JSONArray items = o.optJSONArray("items");
            updating = true;
            rows.clear();
            b.itemsContainer.removeAllViews();
            for (int i = 0; items != null && i < items.length() && i < 30; i++) {
                org.json.JSONObject it = items.optJSONObject(i);
                if (it == null) {
                    continue;
                }
                String name = it.optString("name", "").trim();
                double qty = it.optDouble("qty", 1);
                Product p = findProduct(name);
                if (p == null && !name.isEmpty()) {
                    for (ProductStock ps : products) {
                        String pn = ps.product.name == null ? "" : ps.product.name.toLowerCase(Locale.ROOT);
                        if (!pn.isEmpty() && (pn.contains(name.toLowerCase(Locale.ROOT)) || name.toLowerCase(Locale.ROOT).contains(pn))) {
                            p = ps.product;
                            break;
                        }
                    }
                }
                addRow(p, qty > 0 ? qty : 1);
                ItemSalesLineBinding row = rows.get(rows.size() - 1);
                if (p == null && !name.isEmpty()) {
                    makeCustom(row, name);
                }
                if (!it.isNull("price") && it.optDouble("price", 0) > 0) {
                    row.etPrice.setText(MoneyUtil.plain(it.optDouble("price")));
                }
            }
            if (rows.isEmpty()) {
                addRow(null, 1);
            }
        } catch (Exception e) {
            if (rows.isEmpty()) {
                addRow(null, 1);
            }
        } finally {
            updating = false;
            recalc();
        }
    }

    private void load(InvoiceWithItems full) {
        editing = full.invoice;
        b.actCustomer.setText(Invoice.TYPE_SALES.equals(editing.type) && editing.vendorName != null
                && !editing.vendorName.isEmpty() ? editing.vendorName : walkIn, false);
        b.etInvoiceNo.setText(editing.invoiceNo);
        dateMillis = editing.date;
        b.etDate.setText(DateUtil.format(dateMillis));
        dueMillis = editing.dueDate;
        b.etDue.setText(dueMillis > 0 ? DateUtil.format(dueMillis) : "");
        b.etNotes.setText(editing.notes);
        float rate = editing.subtotal > 0 ? (float) (editing.tax / editing.subtotal * 100) : 0f;
        b.etTaxRate.setText(rate > 0 ? MoneyUtil.plain(rate) : "");
        if (Invoice.STATUS_PAID.equals(editing.status)) {
            b.statusGroup.check(R.id.chipPaid);
        } else if (Invoice.STATUS_PARTIAL.equals(editing.status)) {
            b.statusGroup.check(R.id.chipPartial);
            b.etReceived.setText(MoneyUtil.plain(editing.paidAmount));
        } else {
            b.statusGroup.check(R.id.chipUnpaid);
        }
        updating = true;
        rows.clear();
        b.itemsContainer.removeAllViews();
        for (LineItem li : full.items) {
            Product p = null;
            for (ProductStock ps : products) {
                if (ps.product.id.equals(li.productId)) {
                    p = ps.product;
                }
            }
            addRow(p, li.qty);
            ItemSalesLineBinding row = rows.get(rows.size() - 1);
            if (p == null && li.description != null && !li.description.isEmpty()) {
                makeCustom(row, li.description);
            }
            row.etPrice.setText(li.unitPrice > 0 ? MoneyUtil.plain(li.unitPrice) : "");
        }
        updating = false;
        recalc();
    }

    private void pickDate(boolean due) {
        Calendar c = Calendar.getInstance();
        long cur = due ? dueMillis : dateMillis;
        if (cur > 0) {
            c.setTimeInMillis(cur);
        }
        DatePickerDialog d = new DatePickerDialog(this, (v, y, m, day) -> {
            long t = DateUtil.noon(y, m + 1, day);
            if (due) {
                dueMillis = t;
                b.etDue.setText(DateUtil.format(t));
            } else {
                dateMillis = t;
                b.etDate.setText(DateUtil.format(t));
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        if (due) {
            d.setButton(android.content.DialogInterface.BUTTON_NEUTRAL, getString(R.string.clear_due_date), (dlg, w) -> {
                dueMillis = 0;
                b.etDue.setText("");
            });
        }
        d.show();
    }

    // ------------------------------------------------------------------ rows

    private static class Watcher implements TextWatcher {
        private final Runnable r;

        Watcher(Runnable r) {
            this.r = r;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int a, int c, int d) {
        }

        @Override
        public void onTextChanged(CharSequence s, int a, int c, int d) {
        }

        @Override
        public void afterTextChanged(Editable s) {
            r.run();
        }
    }

    private void addRowForProduct(ProductStock ps) {
        addRow(ps.product, 1);
        recalc();
    }

    private void addRowForProduct(Product p) {
        for (ProductStock ps : products) {
            if (ps.product.id.equals(p.id)) {
                addRowForProduct(ps);
                return;
            }
        }
        addRow(p, 1);
        recalc();
    }

    private void addRow(Product p, double qty) {
        ItemSalesLineBinding row = ItemSalesLineBinding.inflate(getLayoutInflater(), b.itemsContainer, false);
        row.actItem.setAdapter(productAdapter);
        row.etQty.setText(qty == Math.floor(qty) ? String.valueOf((long) qty) : String.valueOf(qty));
        if (p != null) {
            bindProduct(row, p);
        }
        row.actItem.setOnItemClickListener((parent, v, pos, id) -> {
            if (pos >= products.size()) {
                row.etPrice.setText("");
                makeCustom(row, "");
            } else {
                bindProduct(row, products.get(pos).product);
            }
            recalc();
        });
        row.btnMinus.setOnClickListener(v -> stepQty(row, -1));
        row.btnPlus.setOnClickListener(v -> stepQty(row, 1));
        Watcher w = new Watcher(this::recalc);
        row.etQty.addTextChangedListener(w);
        row.etPrice.addTextChangedListener(w);
        row.btnRemove.setOnClickListener(v -> {
            b.itemsContainer.removeView(row.getRoot());
            rows.remove(row);
            recalc();
        });
        rows.add(row);
        b.itemsContainer.addView(row.getRoot());
    }

    private void stepQty(ItemSalesLineBinding row, int delta) {
        double q = MoneyUtil.parse(text(row.etQty));
        q = Math.max(1, (q <= 0 ? 1 : q) + delta);
        row.etQty.setText(trim(q));
    }

    private Product findProduct(String name) {
        if (name == null) {
            return null;
        }
        for (ProductStock ps : products) {
            if (ps.product.name != null && ps.product.name.equalsIgnoreCase(name.trim())) {
                return ps.product;
            }
        }
        return null;
    }

    private ProductStock findStock(String productId) {
        for (ProductStock ps : products) {
            if (ps.product.id.equals(productId)) {
                return ps;
            }
        }
        return null;
    }

    private String text(android.widget.TextView t) {
        return t.getText() == null ? "" : t.getText().toString().trim();
    }

    private double subtotal() {
        double s = 0;
        for (ItemSalesLineBinding r : rows) {
            double q = MoneyUtil.parse(text(r.etQty));
            double p = MoneyUtil.parse(text(r.etPrice));
            double line = (q <= 0 ? 1 : q) * p;
            r.tvLineTotal.setText(MoneyUtil.format(line, prefs.getCurrency()));
            s += line;
        }
        return s;
    }

    private void recalc() {
        if (updating) {
            return;
        }
        double sub = subtotal();
        double rate = MoneyUtil.parse(text(b.etTaxRate));
        double tax = sub * rate / 100.0;
        String cur = prefs.getCurrency();
        b.tvSubtotal.setText(getString(R.string.subtotal_fmt, MoneyUtil.format(sub, cur)));
        b.tvTax.setText(getString(R.string.tax_fmt, MoneyUtil.format(tax, cur)));
        b.tvTotal.setText(MoneyUtil.format(sub + tax, cur));
        refreshInfo();
    }

    // ------------------------------------------------------------------ saving

    private void save() {
        List<LineItem> items = new ArrayList<>();
        StringBuilder lowStock = new StringBuilder();
        double sub = 0;
        for (ItemSalesLineBinding r : rows) {
            String name = text(r.actItem);
            double qty = MoneyUtil.parse(text(r.etQty));
            double price = MoneyUtil.parse(text(r.etPrice));
            if (qty <= 0) {
                qty = 1;
            }
            double amount = qty * price;
            if (name.isEmpty() && amount <= 0) {
                continue;
            }
            LineItem li = new LineItem();
            li.description = name;
            li.qty = qty;
            li.unitPrice = price;
            li.amount = amount;
            Product p = (Product) r.getRoot().getTag();
            if (p == null) {
                p = findProduct(name);
            }
            if (p != null) {
                li.productId = p.id;
                ProductStock ps = findStock(p.id);
                if (ps != null && ps.stock < qty) {
                    lowStock.append(p.name).append(' ');
                }
            }
            items.add(li);
            sub += amount;
        }
        if (items.isEmpty() || sub <= 0) {
            Toast.makeText(this, R.string.sale_needs_items, Toast.LENGTH_LONG).show();
            return;
        }
        double rate = MoneyUtil.parse(text(b.etTaxRate));
        double tax = Math.round(sub * rate) / 100.0;
        double total = sub + tax;

        String status = Invoice.STATUS_PAID;
        double paid = total;
        int checked = b.statusGroup.getCheckedChipId();
        if (checked == R.id.chipUnpaid) {
            status = Invoice.STATUS_UNPAID;
            paid = 0;
        } else if (checked == R.id.chipPartial) {
            paid = Math.min(MoneyUtil.parse(text(b.etReceived)), total);
            if (paid <= 0) {
                status = Invoice.STATUS_UNPAID;
            } else if (paid >= total - 0.005) {
                status = Invoice.STATUS_PAID;
                paid = total;
            } else {
                status = Invoice.STATUS_PARTIAL;
            }
        }

        Invoice inv = editing != null ? editing : new Invoice();
        String customer = text(b.actCustomer);
        if (customer.equals(walkIn) || customer.equals(getString(R.string.add_new_customer))) {
            customer = "";
        }
        String oldName = inv.vendorName;
        inv.type = Invoice.TYPE_SALES;
        inv.vendorName = customer.isEmpty() ? getString(R.string.walk_in) : customer;
        if (editing != null && oldName != null && !oldName.equalsIgnoreCase(inv.vendorName)) {
            inv.partyId = null;
        }
        if (customer.isEmpty()) {
            inv.partyId = null;
        }
        inv.invoiceNo = text(b.etInvoiceNo);
        inv.date = dateMillis;
        inv.dueDate = dueMillis;
        inv.subtotal = sub;
        inv.tax = tax;
        inv.total = total;
        inv.currency = prefs.getCurrency();
        inv.categoryId = Category.OTHER_ID;
        inv.notes = text(b.etNotes);
        inv.status = status;
        inv.paidAmount = paid;
        inv.extractionSource = Invoice.SOURCE_MANUAL;

        b.btnSave.setEnabled(false);
        String warn = lowStock.toString().trim();
        AppRepository.get(this).saveInvoice(inv, items, null, ok -> {
            if (Boolean.TRUE.equals(ok)) {
                Toast.makeText(this, R.string.sale_saved, Toast.LENGTH_SHORT).show();
                if (!warn.isEmpty()) {
                    Toast.makeText(this, getString(R.string.stock_went_negative, warn), Toast.LENGTH_LONG).show();
                }
                finish();
            } else {
                b.btnSave.setEnabled(true);
                Toast.makeText(this, R.string.save_failed, Toast.LENGTH_LONG).show();
            }
        });
    }
}
