package com.foodconnect.app.utils;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.DrawableRes;
import androidx.core.content.ContextCompat;

import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Shared Google Maps, Geocoder, distance calculation, custom marker, and navigation utilities.
 */
public final class MapUtil {

    public interface GeocodeCallback {
        void onResult(String addressLine);
    }

    public interface ForwardGeocodeCallback {
        void onResult(double lat, double lng, String formattedAddress);
        void onNotFound();
    }

    private static final ExecutorService GEOCODER_EXECUTOR = Executors.newSingleThreadExecutor();
    private static Handler mainHandler;

    private static Handler getMainHandler() {
        if (mainHandler == null) {
            mainHandler = new Handler(Looper.getMainLooper());
        }
        return mainHandler;
    }

    private MapUtil() {
    }

    /**
     * Calculates straight-line distance in kilometers between two coordinates.
     */
    public static double calculateDistanceKm(double startLat, double startLng,
                                             double endLat, double endLng) {
        if ((startLat == 0.0 && startLng == 0.0) || (endLat == 0.0 && endLng == 0.0)) {
            return -1.0;
        }
        float[] results = new float[1];
        Location.distanceBetween(startLat, startLng, endLat, endLng, results);
        return results[0] / 1000.0;
    }

    /**
     * Formats distance cleanly as meters (< 1 km) or kilometers (e.g., "2.4 km").
     */
    public static String formatDistance(double distanceKm) {
        if (distanceKm < 0) {
            return "";
        }
        if (distanceKm < 1.0) {
            int meters = (int) Math.round(distanceKm * 1000.0);
            return meters + " m away";
        }
        return String.format(Locale.getDefault(), "%.1f km away", distanceKm);
    }

    /**
     * Reverse geocodes coordinates into a formatted street address on a background thread
     * (using the modern Android 13+ async Geocoder API when available).
     */
    public static void reverseGeocode(Context context, double lat, double lng, GeocodeCallback callback) {
        if (context == null || callback == null) {
            return;
        }
        Geocoder geocoder = new Geocoder(context.getApplicationContext(), Locale.getDefault());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(lat, lng, 1, addresses -> {
                String formatted = extractAddressLine(addresses);
                getMainHandler().post(() -> callback.onResult(formatted));
            });
        } else {
            GEOCODER_EXECUTOR.execute(() -> {
                String formatted = "";
                try {
                    @SuppressWarnings("deprecation")
                    List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);
                    formatted = extractAddressLine(addresses);
                } catch (IOException ignored) {
                }
                final String result = formatted;
                getMainHandler().post(() -> callback.onResult(result));
            });
        }
    }

    /**
     * Forward geocodes a text query into coordinates and a formatted address.
     */
    public static void searchAddress(Context context, String query, ForwardGeocodeCallback callback) {
        if (context == null || callback == null || query == null || query.trim().isEmpty()) {
            return;
        }
        Geocoder geocoder = new Geocoder(context.getApplicationContext(), Locale.getDefault());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocationName(query.trim(), 1, addresses ->
                    getMainHandler().post(() -> dispatchForwardResult(addresses, callback))
            );
        } else {
            GEOCODER_EXECUTOR.execute(() -> {
                List<Address> addresses = null;
                try {
                    @SuppressWarnings("deprecation")
                    List<Address> fetched = geocoder.getFromLocationName(query.trim(), 1);
                    addresses = fetched;
                } catch (IOException ignored) {
                }
                final List<Address> finalAddresses = addresses;
                getMainHandler().post(() -> dispatchForwardResult(finalAddresses, callback));
            });
        }
    }

    private static void dispatchForwardResult(List<Address> addresses, ForwardGeocodeCallback callback) {
        if (addresses != null && !addresses.isEmpty()) {
            Address addr = addresses.get(0);
            String line = addr.getAddressLine(0);
            callback.onResult(addr.getLatitude(), addr.getLongitude(), line != null ? line : "");
        } else {
            callback.onNotFound();
        }
    }

    private static String extractAddressLine(List<Address> addresses) {
        if (addresses != null && !addresses.isEmpty()) {
            String line = addresses.get(0).getAddressLine(0);
            return line != null ? line : "";
        }
        return "";
    }

    /**
     * Converts a vector drawable resource into a BitmapDescriptor for custom Google Map markers.
     */
    public static BitmapDescriptor bitmapDescriptorFromVector(Context context, @DrawableRes int vectorResId) {
        Drawable vectorDrawable = ContextCompat.getDrawable(context, vectorResId);
        if (vectorDrawable == null) {
            return BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN);
        }
        int width = vectorDrawable.getIntrinsicWidth();
        int height = vectorDrawable.getIntrinsicHeight();
        vectorDrawable.setBounds(0, 0, width, height);
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        vectorDrawable.draw(canvas);
        return BitmapDescriptorFactory.fromBitmap(bitmap);
    }

    /**
     * Opens turn-by-turn navigation in the Google Maps app, falling back to browser directions if unavailable.
     */
    public static void openGoogleMapsNavigation(Context context, double destLat, double destLng) {
        Uri navUri = Uri.parse(String.format(Locale.US, "google.navigation:q=%f,%f", destLat, destLng));
        Intent mapIntent = new Intent(Intent.ACTION_VIEW, navUri);
        mapIntent.setPackage("com.google.android.apps.maps");
        try {
            context.startActivity(mapIntent);
        } catch (ActivityNotFoundException e) {
            Uri webUri = Uri.parse(String.format(
                    Locale.US,
                    "https://www.google.com/maps/dir/?api=1&destination=%f,%f",
                    destLat,
                    destLng
            ));
            context.startActivity(new Intent(Intent.ACTION_VIEW, webUri));
        }
    }
}
