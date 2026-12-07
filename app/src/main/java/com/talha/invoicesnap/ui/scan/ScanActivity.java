package com.talha.invoicesnap.ui.scan;

import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.ai.ExtractionResult;
import com.talha.invoicesnap.ai.ResultJson;
import com.talha.invoicesnap.databinding.ActivityScanBinding;
import com.talha.invoicesnap.ui.review.ReviewActivity;
import com.talha.invoicesnap.util.ImageUtil;

import java.io.File;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Step 1 of the main flow: get a photo (camera or gallery), run the AI pipeline,
 * then hand the result to the review screen.
 */
public class ScanActivity extends AppCompatActivity {

    private static final String STATE_PENDING = "pending_photo";
    private static final int MAX_DIM = 1600;

    private ActivityScanBinding b;
    private ScanViewModel vm;
    private File pendingPhoto;
    private File savedImage;
    private boolean handedOver;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final ActivityResultLauncher<Uri> takePicture =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), ok -> {
                if (Boolean.TRUE.equals(ok) && pendingPhoto != null && pendingPhoto.length() > 0) {
                    processFile(pendingPhoto);
                }
            });

    private final ActivityResultLauncher<String> pickImage =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    copyAndProcess(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityScanBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        vm = new ViewModelProvider(this).get(ScanViewModel.class);

        if (savedInstanceState != null) {
            String p = savedInstanceState.getString(STATE_PENDING);
            if (p != null) {
                pendingPhoto = new File(p);
            }
        }

        b.toolbar.setNavigationOnClickListener(v -> finish());
        b.btnCamera.setOnClickListener(v -> openCamera());
        b.btnGallery.setOnClickListener(v -> pickImage.launch("image/*"));
        b.btnManual.setOnClickListener(v -> {
            startActivity(new Intent(this, ReviewActivity.class));
            finish();
        });

        vm.getLoading().observe(this, loading -> {
            boolean on = Boolean.TRUE.equals(loading);
            b.loading.setVisibility(on ? View.VISIBLE : View.GONE);
            b.btnCamera.setEnabled(!on);
            b.btnGallery.setEnabled(!on);
            b.btnManual.setEnabled(!on);
        });
        vm.getResult().observe(this, result -> {
            if (result == null) {
                return;
            }
            openReview(result);
            vm.consume();
        });
        vm.getMulti().observe(this, list -> {
            if (list == null) {
                return;
            }
            vm.consume();
            handleMany(list);
        });
        vm.getError().observe(this, error -> {
            if (error == null) {
                return;
            }
            vm.consume();
            if ("NEEDS_AI".equals(error)) {
                Snackbar.make(b.getRoot(), R.string.scan_multi_needs_ai, Snackbar.LENGTH_LONG).show();
                return;
            }
            Snackbar.make(b.getRoot(), R.string.scan_failed, Snackbar.LENGTH_INDEFINITE)
                    .setAction(R.string.enter_manually, v -> openReview(null))
                    .show();
        });
    }

    private void openCamera() {
        try {
            File dir = new File(getCacheDir(), "camera");
            if (!dir.exists() && !dir.mkdirs()) {
                throw new IllegalStateException("cache");
            }
            pendingPhoto = new File(dir, "capture_" + System.currentTimeMillis() + ".jpg");
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", pendingPhoto);
            takePicture.launch(uri);
        } catch (Exception e) {
            Snackbar.make(b.getRoot(), R.string.camera_unavailable, Snackbar.LENGTH_LONG).show();
        }
    }

    private void copyAndProcess(Uri uri) {
        b.loading.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            try {
                File tmp = new File(new File(getCacheDir(), "camera"), "pick_" + System.currentTimeMillis() + ".jpg");
                ImageUtil.copyUriToFile(this, uri, tmp);
                runOnUiThread(() -> processFile(tmp));
            } catch (Exception e) {
                runOnUiThread(() -> {
                    b.loading.setVisibility(View.GONE);
                    Snackbar.make(b.getRoot(), R.string.image_read_failed, Snackbar.LENGTH_LONG).show();
                });
            }
        });
    }

    /** Decodes, rotates, downsizes and stores the photo, then starts AI extraction. */
    private void processFile(File source) {
        b.loading.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            try {
                Bitmap bmp = ImageUtil.decodeScaled(source, MAX_DIM);
                File dest = new File(new File(getFilesDir(), "receipts"), UUID.randomUUID() + ".jpg");
                ImageUtil.saveJpeg(bmp, dest, 88);
                //noinspection ResultOfMethodCallIgnored
                source.delete();
                runOnUiThread(() -> {
                    savedImage = dest;
                    b.placeholder.setVisibility(View.GONE);
                    b.ivPreview.setImageBitmap(bmp);
                    if (b.cbMulti.isChecked()) {
                        vm.extractMany(bmp);
                    } else {
                        vm.extract(bmp);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    b.loading.setVisibility(View.GONE);
                    Snackbar.make(b.getRoot(), R.string.image_read_failed, Snackbar.LENGTH_LONG).show();
                });
            }
        });
    }

    /** Several bills in one photo: one found opens the normal review, more than one asks which to save. */
    private void handleMany(java.util.List<ExtractionResult> found) {
        java.util.List<ExtractionResult> bills = new java.util.ArrayList<>();
        for (ExtractionResult r : found) {
            if (r.total != null && r.total > 0) {
                bills.add(r);
            }
        }
        if (bills.isEmpty()) {
            Snackbar.make(b.getRoot(), R.string.scan_multi_none, Snackbar.LENGTH_LONG).show();
            return;
        }
        if (bills.size() == 1) {
            openReview(bills.get(0));
            return;
        }
        String[] labels = new String[bills.size()];
        boolean[] checked = new boolean[bills.size()];
        for (int i = 0; i < bills.size(); i++) {
            ExtractionResult r = bills.get(i);
            labels[i] = (r.vendor == null || r.vendor.isEmpty() ? "?" : r.vendor) + "  -  "
                    + com.talha.invoicesnap.util.MoneyUtil.plain(r.total);
            checked[i] = true;
        }
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.scan_multi_found, bills.size()))
                .setMultiChoiceItems(labels, checked, (d, which, on) -> checked[which] = on)
                .setPositiveButton(R.string.scan_multi_save, (d, w) -> {
                    java.util.List<ExtractionResult> chosen = new java.util.ArrayList<>();
                    for (int i = 0; i < bills.size(); i++) {
                        if (checked[i]) {
                            chosen.add(bills.get(i));
                        }
                    }
                    b.loading.setVisibility(View.VISIBLE);
                    com.talha.invoicesnap.data.AppRepository.get(this).saveScannedBills(chosen,
                            savedImage == null ? null : savedImage.getAbsolutePath(), counts -> {
                                b.loading.setVisibility(View.GONE);
                                String msg = getString(R.string.scan_multi_saved, counts[0])
                                        + (counts[1] > 0 ? "\n" + getString(R.string.scan_multi_skipped, counts[1]) : "");
                                android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_LONG).show();
                                handedOver = true;
                                finish();
                            });
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void openReview(ExtractionResult result) {
        Intent i = new Intent(this, ReviewActivity.class);
        if (savedImage != null) {
            i.putExtra(ReviewActivity.EXTRA_IMAGE_PATH, savedImage.getAbsolutePath());
        }
        if (result != null) {
            i.putExtra(ReviewActivity.EXTRA_RESULT_JSON, ResultJson.toJson(result));
        }
        handedOver = true;
        startActivity(i);
        finish();
    }

    @Override
    protected void onSaveInstanceState(android.os.Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pendingPhoto != null) {
            outState.putString(STATE_PENDING, pendingPhoto.getAbsolutePath());
        }
    }

    @Override
    protected void onDestroy() {
        executor.shutdown();
        if (!handedOver && isFinishing() && savedImage != null) {
            //noinspection ResultOfMethodCallIgnored
            savedImage.delete(); // user left before the review screen: drop the stored photo
        }
        super.onDestroy();
    }
}
