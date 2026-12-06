package com.talha.invoicesnap.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;

import androidx.exifinterface.media.ExifInterface;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ImageUtil {

    private static final ExecutorService EXEC = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private ImageUtil() {
    }

    /** Loads a receipt photo into an ImageView off the main thread. */
    public static void loadInto(ImageView view, String path, int maxDim) {
        view.setTag(path);
        if (path == null) {
            view.setImageDrawable(null);
            return;
        }
        EXEC.execute(() -> {
            try {
                Bitmap bmp = decodeScaled(new File(path), maxDim);
                MAIN.post(() -> {
                    if (path.equals(view.getTag())) {
                        view.setImageBitmap(bmp);
                    }
                });
            } catch (Exception ignored) {
                // missing or unreadable file: leave the view empty
            }
        });
    }

    /** Decodes an image, fixes EXIF rotation and scales it so the longest side is at most maxDim. */
    public static Bitmap decodeScaled(File file, int maxDim) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("Not a valid image");
        }
        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap bmp = BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        if (bmp == null) {
            throw new IOException("Could not decode image");
        }

        Matrix matrix = new Matrix();
        int orientation = new ExifInterface(file.getAbsolutePath())
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90:
                matrix.postRotate(90);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                matrix.postRotate(180);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                matrix.postRotate(270);
                break;
            default:
                break;
        }
        float scale = Math.min(1f, (float) maxDim / Math.max(bmp.getWidth(), bmp.getHeight()));
        if (scale < 1f) {
            matrix.postScale(scale, scale);
        }
        if (!matrix.isIdentity()) {
            Bitmap out = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), matrix, true);
            if (out != bmp) {
                bmp.recycle();
            }
            bmp = out;
        }
        return bmp;
    }

    public static void saveJpeg(Bitmap bitmap, File dest, int quality) throws IOException {
        File parent = dest.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Cannot create folder");
        }
        try (OutputStream os = new FileOutputStream(dest)) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, os);
        }
    }

    public static void copyUriToFile(Context context, Uri uri, File dest) throws IOException {
        File parent = dest.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Cannot create folder");
        }
        try (InputStream in = context.getContentResolver().openInputStream(uri);
             OutputStream out = new FileOutputStream(dest)) {
            if (in == null) {
                throw new IOException("Cannot open image");
            }
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
        }
    }
}
