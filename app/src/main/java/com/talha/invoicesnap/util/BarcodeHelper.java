package com.talha.invoicesnap.util;

import android.app.Activity;
import android.widget.Toast;

import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner;
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;
import com.talha.invoicesnap.R;

/** Scans one barcode or QR code with Google's code scanner (needs Google Play services). */
public final class BarcodeHelper {

    public interface Result {
        void onCode(String value);
    }

    private BarcodeHelper() {
    }

    public static void scan(Activity activity, Result result) {
        GmsBarcodeScannerOptions options = new GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
                .build();
        GmsBarcodeScanner scanner = GmsBarcodeScanning.getClient(activity, options);
        scanner.startScan()
                .addOnSuccessListener(barcode -> {
                    String v = barcode.getRawValue();
                    if (v != null && !v.isEmpty()) {
                        result.onCode(v);
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(activity, R.string.barcode_unavailable,
                        Toast.LENGTH_LONG).show());
    }
}
