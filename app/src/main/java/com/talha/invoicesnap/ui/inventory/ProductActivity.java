package com.talha.invoicesnap.ui.inventory;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.BizRepository;
import com.talha.invoicesnap.data.Product;
import com.talha.invoicesnap.data.ProductStock;
import com.talha.invoicesnap.data.StockMovement;
import com.talha.invoicesnap.databinding.ActivityProductBinding;
import com.talha.invoicesnap.util.BarcodeHelper;
import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.MoneyUtil;

import java.util.List;

/** Create or edit a product, adjust its stock and see its stock history. */
public class ProductActivity extends AppCompatActivity {

    public static final String EXTRA_ID = "product_id";
    public static final String EXTRA_BARCODE = "barcode";

    private ActivityProductBinding b;
    private BizRepository biz;
    private Product product;
    private String id;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityProductBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        biz = BizRepository.get(this);
        id = getIntent().getStringExtra(EXTRA_ID);

        b.toolbar.setNavigationOnClickListener(v -> finish());
        setupDropdowns();
        b.etUnit.setText("pcs", false);
        String code = getIntent().getStringExtra(EXTRA_BARCODE);
        if (code != null) {
            b.etBarcode.setText(code);
        }
        // The scan icon is the end icon of the barcode field's TextInputLayout.
        ((com.google.android.material.textfield.TextInputLayout) b.etBarcode.getParent().getParent())
                .setEndIconOnClickListener(v -> BarcodeHelper.scan(this, c -> b.etBarcode.setText(c)));
        b.btnSave.setOnClickListener(v -> save());

        if (id != null) {
            b.tilOpening.setVisibility(View.GONE);
            b.toolbar.getMenu().add(0, 1, 0, R.string.action_delete);
            b.toolbar.setOnMenuItemClickListener(item -> {
                confirmDelete();
                return true;
            });
            biz.getProduct(id, ps -> {
                if (ps == null) {
                    finish();
                    return;
                }
                product = ps.product;
                fill(ps);
            });
            biz.observeMovements(id).observe(this, this::showHistory);
            b.btnStockIn.setOnClickListener(v -> askQty(true));
            b.btnStockOut.setOnClickListener(v -> askQty(false));
        }
    }

    private static final String[] DEFAULT_CATEGORIES = {"Grocery", "Beverages", "Snacks", "Dairy", "Household",
            "Personal care", "Medicine", "Electronics", "Clothing", "Stationery", "Hardware", "Other"};
    private static final String[] UNITS = {"pcs", "kg", "g", "litre", "ml", "dozen", "pack", "box", "carton",
            "bottle", "meter"};
    private static final String[] REORDER_PRESETS = {"5", "10", "20", "50", "100"};

    /** Category, unit and reorder level are dropdowns you can also type into. */
    private void setupDropdowns() {
        b.etUnit.setAdapter(new com.talha.invoicesnap.ui.common.DropdownAdapter(this,
                new java.util.ArrayList<>(java.util.Arrays.asList(UNITS))));
        b.etReorder.setAdapter(new com.talha.invoicesnap.ui.common.DropdownAdapter(this,
                new java.util.ArrayList<>(java.util.Arrays.asList(REORDER_PRESETS))));
        com.talha.invoicesnap.ui.common.DropdownAdapter cats = new com.talha.invoicesnap.ui.common.DropdownAdapter(this,
                new java.util.ArrayList<>(java.util.Arrays.asList(DEFAULT_CATEGORIES)));
        b.etCategory.setAdapter(cats);
        // Categories you already used come first, then the standard ones that are not used yet.
        biz.getProductCategories(used -> {
            java.util.LinkedHashSet<String> all = new java.util.LinkedHashSet<>();
            if (used != null) {
                all.addAll(used);
            }
            all.addAll(java.util.Arrays.asList(DEFAULT_CATEGORIES));
            cats.setItems(new java.util.ArrayList<>(all));
        });
    }

    private void fill(ProductStock ps) {
        Product p = ps.product;
        b.etName.setText(p.name);
        b.etSku.setText(p.sku);
        b.etBarcode.setText(p.barcode);
        b.etCategory.setText(p.category, false);
        b.etUnit.setText(p.unit, false);
        b.etReorder.setText(p.reorderLevel > 0 ? MoneyUtil.plain(p.reorderLevel) : "", false);
        b.etPurchase.setText(p.purchasePrice > 0 ? MoneyUtil.plain(p.purchasePrice) : "");
        b.etSelling.setText(p.sellingPrice > 0 ? MoneyUtil.plain(p.sellingPrice) : "");
        showStock(ps.stock);
    }

    private void showStock(double stock) {
        b.tvStock.setVisibility(View.VISIBLE);
        b.stockButtons.setVisibility(View.VISIBLE);
        b.tvStock.setText(getString(R.string.current_stock, InventoryFragment.trim(stock)));
    }

    private String text(EditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }

    private void save() {
        String name = text(b.etName);
        if (name.isEmpty()) {
            Toast.makeText(this, R.string.product_name_required, Toast.LENGTH_SHORT).show();
            return;
        }
        String barcode = text(b.etBarcode);
        Runnable doSave = () -> {
            Product p = product != null ? product : new Product();
            p.name = name;
            p.sku = text(b.etSku);
            p.barcode = barcode;
            p.category = text(b.etCategory);
            p.unit = text(b.etUnit).isEmpty() ? "pcs" : text(b.etUnit);
            p.reorderLevel = MoneyUtil.parse(text(b.etReorder));
            p.purchasePrice = MoneyUtil.parse(text(b.etPurchase));
            p.sellingPrice = MoneyUtil.parse(text(b.etSelling));
            double opening = MoneyUtil.parse(text(b.etOpening));
            biz.saveProduct(p, opening, ok -> {
                Toast.makeText(this, R.string.product_saved, Toast.LENGTH_SHORT).show();
                finish();
            });
        };
        if (barcode.isEmpty()) {
            doSave.run();
            return;
        }
        biz.findByBarcode(barcode, other -> {
            if (other != null && !other.id.equals(id)) {
                Toast.makeText(this, getString(R.string.barcode_in_use, other.name), Toast.LENGTH_LONG).show();
            } else {
                doSave.run();
            }
        });
    }

    private void askQty(boolean in) {
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(60, 20, 60, 0);
        EditText qty = new EditText(this);
        qty.setHint(R.string.quantity);
        qty.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText note = new EditText(this);
        note.setHint(R.string.payment_note);
        box.addView(qty);
        box.addView(note);
        new MaterialAlertDialogBuilder(this)
                .setTitle(in ? R.string.stock_in : R.string.stock_out)
                .setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) -> {
                    double q = MoneyUtil.parse(qty.getText().toString());
                    if (q <= 0) {
                        return;
                    }
                    biz.adjustStock(id, in ? q : -q, note.getText().toString().trim(), ok ->
                            biz.getProduct(id, ps -> {
                                if (ps != null) {
                                    showStock(ps.stock);
                                }
                            }));
                })
                .show();
    }

    private void showHistory(List<StockMovement> list) {
        b.historyContainer.removeAllViews();
        b.tvHistory.setVisibility(list == null || list.isEmpty() ? View.GONE : View.VISIBLE);
        if (list == null) {
            return;
        }
        for (StockMovement m : list) {
            TextView tv = new TextView(this);
            tv.setText(getString(R.string.movement_fmt, DateUtil.format(m.date), (m.qty > 0 ? "+" : "") + InventoryFragment.trim(m.qty),
                    m.note == null || m.note.isEmpty() ? m.type : m.note));
            tv.setPadding(0, 8, 0, 0);
            b.historyContainer.addView(tv);
        }
        if (id != null) {
            biz.getProduct(id, ps -> {
                if (ps != null) {
                    showStock(ps.stock);
                }
            });
        }
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.action_delete)
                .setMessage(R.string.delete_product_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.action_delete, (d, w) -> biz.deleteProduct(id, ok -> finish()))
                .show();
    }
}
