package com.foodconnect.app.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import androidx.core.content.FileProvider;

import com.foodconnect.app.BuildConfig;
import com.google.firebase.FirebaseApp;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Shared FileProvider, Bundle Uri, and Firestore-ready Base64 JPEG compression helper.
 */
public final class ImageFileUtil {

    private static final int FIRESTORE_IMAGE_MAX_DIM_PX = 720;
    private static final int FIRESTORE_IMAGE_MAX_BYTES = 220 * 1024;
    private static final ExecutorService IMAGE_EXECUTOR = Executors.newSingleThreadExecutor();
    private static Handler mainHandler;

    public interface ImageEncodeCallback {
        void onEncoded(String dataUri);
        void onError(String message);
    }

    private ImageFileUtil() {
    }

    private static Handler getMainHandler() {
        if (mainHandler == null) {
            mainHandler = new Handler(Looper.getMainLooper());
        }
        return mainHandler;
    }

    /**
     * Creates a temporary JPEG file in cache/images and returns its FileProvider content URI.
     */
    public static Uri createTempCameraUri(Context context, String prefix) throws IOException {
        File imagesDir = new File(context.getCacheDir(), "images");
        if (!imagesDir.exists() && !imagesDir.mkdirs()) {
            throw new IOException("Unable to create cache images directory");
        }
        File tempFile = File.createTempFile(prefix, ".jpg", imagesDir);
        return FileProvider.getUriForFile(
                context,
                BuildConfig.APPLICATION_ID + ".fileprovider",
                tempFile
        );
    }

    /**
     * Retrieves a Uri from a savedInstanceState Bundle without using deprecated APIs on Android 13+.
     */
    @SuppressWarnings("deprecation")
    public static Uri getParcelableUri(Bundle bundle, String key) {
        if (bundle == null || key == null) {
            return null;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return bundle.getParcelable(key, Uri.class);
        }
        return bundle.getParcelable(key);
    }

    /**
     * Compresses an image URI asynchronously into a compact Base64 Data URI string
     * safe to store directly inside a Cloud Firestore document (well under the 1 MiB limit).
     */
    public static void encodeUriToDataUriAsync(Uri uri, ImageEncodeCallback callback) {
        if (uri == null) {
            callback.onError("No image selected.");
            return;
        }
        Context appContext = FirebaseApp.getInstance().getApplicationContext();
        IMAGE_EXECUTOR.execute(() -> {
            try {
                byte[] jpegBytes = compressUriToJpegBytesWithLimit(
                        appContext, uri, FIRESTORE_IMAGE_MAX_DIM_PX, FIRESTORE_IMAGE_MAX_BYTES);
                String dataUri = "data:image/jpeg;base64,"
                        + Base64.encodeToString(jpegBytes, Base64.NO_WRAP);
                getMainHandler().post(() -> callback.onEncoded(dataUri));
            } catch (Exception e) {
                getMainHandler().post(() -> callback.onError(
                        "Unable to read the selected image. Please choose or capture the photo again."));
            }
        });
    }

    public static byte[] compressUriToJpegBytesWithLimit(Context context,
                                                         Uri uri,
                                                         int initialMaxDimPx,
                                                         int maxBytes) throws IOException {
        int dim = initialMaxDimPx;
        int quality = 75;
        byte[] bytes = compressUriToJpegBytes(context, uri, dim, quality);

        while (bytes.length > maxBytes && (quality > 40 || dim > 360)) {
            if (quality > 45) {
                quality -= 15;
            } else {
                dim = Math.max(360, Math.round(dim * 0.75f));
                quality = 60;
            }
            bytes = compressUriToJpegBytes(context, uri, dim, quality);
        }
        return bytes;
    }

    /**
     * Decodes, downscales, and compresses an image URI into JPEG bytes.
     */
    public static byte[] compressUriToJpegBytes(Context context,
                                                Uri uri,
                                                int maxDimensionPx,
                                                int quality) throws IOException {
        if (context == null || uri == null) {
            throw new IOException("Image URI is missing.");
        }

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream boundsStream = context.getContentResolver().openInputStream(uri)) {
            if (boundsStream == null) {
                throw new IOException("Unable to open selected image.");
            }
            BitmapFactory.decodeStream(boundsStream, null, bounds);
        }

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("Selected file is not a valid image.");
        }

        int sampleSize = 1;
        while ((bounds.outWidth / sampleSize) > maxDimensionPx * 2
                || (bounds.outHeight / sampleSize) > maxDimensionPx * 2) {
            sampleSize *= 2;
        }

        BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
        decodeOpts.inSampleSize = sampleSize;
        Bitmap decoded;
        try (InputStream decodeStream = context.getContentResolver().openInputStream(uri)) {
            if (decodeStream == null) {
                throw new IOException("Unable to read selected image.");
            }
            decoded = BitmapFactory.decodeStream(decodeStream, null, decodeOpts);
        }

        if (decoded == null) {
            throw new IOException("Could not decode the selected image.");
        }

        Bitmap scaled = scaleDownIfNeeded(decoded, maxDimensionPx);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, output);
        if (scaled != decoded) {
            scaled.recycle();
        }
        decoded.recycle();
        return output.toByteArray();
    }

    private static Bitmap scaleDownIfNeeded(Bitmap source, int maxDimensionPx) {
        int width = source.getWidth();
        int height = source.getHeight();
        if (width <= maxDimensionPx && height <= maxDimensionPx) {
            return source;
        }
        float ratio = Math.min((float) maxDimensionPx / width, (float) maxDimensionPx / height);
        int targetW = Math.max(1, Math.round(width * ratio));
        int targetH = Math.max(1, Math.round(height * ratio));
        return Bitmap.createScaledBitmap(source, targetW, targetH, true);
    }
}
