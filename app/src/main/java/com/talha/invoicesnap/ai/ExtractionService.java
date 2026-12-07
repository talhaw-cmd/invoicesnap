package com.talha.invoicesnap.ai;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;

import com.talha.invoicesnap.util.NetworkUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The extraction pipeline:
 *   1. ML Kit OCR on the phone (always, works offline)
 *   2. Rule-based parser on the OCR text (offline result)
 *   3. If online and enabled: Gemini reads the image and returns JSON,
 *      gaps are filled from the OCR result
 *   4. Confidence is computed from what was found
 * If Gemini fails for any reason the OCR result is returned with a warning.
 */
public class ExtractionService {

    public interface Listener {
        void onSuccess(ExtractionResult result);

        void onError(String message);
    }

    private static volatile ExtractionService instance;

    private final Context app;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private OcrEngine ocr;
    private GeminiExtractor gemini;

    private ExtractionService(Context context) {
        this.app = context.getApplicationContext();
    }

    public static ExtractionService get(Context context) {
        if (instance == null) {
            synchronized (ExtractionService.class) {
                if (instance == null) {
                    instance = new ExtractionService(context);
                }
            }
        }
        return instance;
    }

    public void extract(Bitmap bitmap, Listener listener) {
        executor.execute(() -> {
            try {
                ExtractionResult result = run(bitmap);
                main.post(() -> listener.onSuccess(result));
            } catch (Exception e) {
                String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                main.post(() -> listener.onError(msg));
            }
        });
    }

    public interface MultiListener {
        void onSuccess(java.util.List<ExtractionResult> results);

        void onError(String message);
    }

    /** Reads several bills from one photo. Needs Gemini and internet; there is no offline version. */
    public void extractMany(Bitmap bitmap, MultiListener listener) {
        executor.execute(() -> {
            try {
                if (!new PrefsManager(app).isUseGemini() || !NetworkUtil.isOnline(app)) {
                    main.post(() -> listener.onError("NEEDS_AI"));
                    return;
                }
                if (gemini == null) {
                    gemini = new GeminiExtractor();
                }
                java.util.List<ExtractionResult> list = gemini.extractMany(bitmap);
                main.post(() -> listener.onSuccess(list));
            } catch (Exception e) {
                String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                main.post(() -> listener.onError(msg));
            }
        });
    }

    private ExtractionResult run(Bitmap bitmap) throws Exception {
        if (ocr == null) {
            ocr = new OcrEngine();
        }
        String text = "";
        String ocrError = null;
        try {
            text = ocr.recognize(bitmap);
        } catch (Exception e) {
            ocrError = e.getMessage();
        }
        ExtractionResult ocrResult = InvoiceParser.parse(text);

        PrefsManager prefs = new PrefsManager(app);
        ExtractionResult finalResult = ocrResult;

        if (prefs.isUseGemini()) {
            if (NetworkUtil.isOnline(app)) {
                try {
                    if (gemini == null) {
                        gemini = new GeminiExtractor();
                    }
                    ExtractionResult g = gemini.extract(bitmap, text);
                    g.mergeMissingFrom(ocrResult);
                    finalResult = g;
                } catch (Exception e) {
                    ocrResult.warning = "AI_FAILED";
                }
            } else {
                ocrResult.warning = "OFFLINE";
            }
        }

        if (ocrError != null && !finalResult.hasCoreData() && "OCR".equals(finalResult.source)) {
            throw new Exception(ocrError);
        }
        finalResult.rawText = text;
        finalResult.computeConfidence();
        return finalResult;
    }
}
