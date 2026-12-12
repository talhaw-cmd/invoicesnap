package com.talha.invoicesnap.ui.business;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.talha.invoicesnap.R;
import com.talha.invoicesnap.databinding.ActivityBusinessBinding;
import com.talha.invoicesnap.util.PrefsManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Business name, contact, logo and default tax: printed on every sales invoice PDF. */
public class BusinessProfileActivity extends AppCompatActivity {

    private ActivityBusinessBinding b;
    private PrefsManager prefs;

    private final ActivityResultLauncher<String> pick =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::onLogoPicked);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityBusinessBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        prefs = new PrefsManager(this);
        b.toolbar.setNavigationOnClickListener(v -> finish());

        b.etBizName.setText(prefs.getBizName());
        b.etBizPhone.setText(prefs.getBizPhone());
        b.etBizAddress.setText(prefs.getBizAddress());
        b.etTaxName.setText(prefs.getTaxName());
        float rate = prefs.getTaxRate();
        b.etTaxRate.setText(rate == 0f ? "" : String.valueOf(rate));
        showLogo();

        b.btnLogo.setOnClickListener(v -> pick.launch("image/*"));
        b.btnSaveBiz.setOnClickListener(v -> save());
    }

    private void showLogo() {
        String path = prefs.getBizLogo();
        if (path != null && !path.isEmpty() && new File(path).exists()) {
            b.imgLogo.setImageBitmap(BitmapFactory.decodeFile(path));
        }
    }

    private void onLogoPicked(Uri uri) {
        if (uri == null) {
            return;
        }
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            Bitmap bmp = BitmapFactory.decodeStream(in);
            if (bmp == null) {
                throw new IllegalStateException("not an image");
            }
            int max = 400;
            float scale = Math.min(1f, max / (float) Math.max(bmp.getWidth(), bmp.getHeight()));
            Bitmap small = scale < 1f
                    ? Bitmap.createScaledBitmap(bmp, Math.round(bmp.getWidth() * scale), Math.round(bmp.getHeight() * scale), true)
                    : bmp;
            File out = new File(getFilesDir(), "business_logo.png");
            try (FileOutputStream os = new FileOutputStream(out)) {
                small.compress(Bitmap.CompressFormat.PNG, 100, os);
            }
            prefs.setBizLogo(out.getAbsolutePath());
            showLogo();
        } catch (Exception e) {
            Toast.makeText(this, R.string.logo_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void save() {
        float rate = 0f;
        String r = b.etTaxRate.getText().toString().trim();
        if (!r.isEmpty()) {
            try {
                rate = Float.parseFloat(r);
            } catch (NumberFormatException e) {
                rate = -1f;
            }
        }
        if (rate < 0f || rate > 100f) {
            b.etTaxRate.setError(getString(R.string.tax_rate_invalid));
            return;
        }
        String taxName = b.etTaxName.getText().toString().trim();
        prefs.setBusiness(b.etBizName.getText().toString().trim(), b.etBizPhone.getText().toString().trim(),
                b.etBizAddress.getText().toString().trim(), taxName.isEmpty() ? "Tax" : taxName, rate);
        Toast.makeText(this, R.string.profile_saved, Toast.LENGTH_SHORT).show();
        finish();
    }
}
