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
import com.google.android.gms.maps.model.LatLng;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Shared Google Maps, Geocoder, India default region, Indian city presets,
 * distance calculation, custom marker, and navigation utilities.
 */
public final class MapUtil {

    // Default map center for India (never defaults to USA)
    public static final double INDIA_CENTER_LAT = 22.5937;
    public static final double INDIA_CENTER_LNG = 78.9629;
    public static final float INDIA_OVERVIEW_ZOOM = 4.8f;
    public static final float CITY_FOCUS_ZOOM = 12.5f;

    public static class CityPreset {
        public final String name;
        public final double lat;
        public final double lng;

        public CityPreset(String name, double lat, double lng) {
            this.name = name;
            this.lat = lat;
            this.lng = lng;
        }
    }

    public static final List<CityPreset> INDIAN_CITIES = Arrays.asList(
            new CityPreset("Ahmedabad, Gujarat", 23.0225, 72.5714),
            new CityPreset("Gandhinagar, Gujarat", 23.2156, 72.6369),
            new CityPreset("Surat, Gujarat", 21.1702, 72.8311),
            new CityPreset("Vadodara, Gujarat", 22.3072, 73.1812),
            new CityPreset("Rajkot, Gujarat", 22.3039, 70.8022),
            new CityPreset("Mumbai, Maharashtra", 19.0760, 72.8777),
            new CityPreset("Pune, Maharashtra", 18.5204, 73.8567),
            new CityPreset("Delhi NCR", 28.6139, 77.2090),
            new CityPreset("Bengaluru, Karnataka", 12.9716, 77.5946),
            new CityPreset("Hyderabad, Telangana", 17.3850, 78.4867),
            new CityPreset("Jaipur, Rajasthan", 26.9124, 75.7873)
    );

    public interface GeocodeCallback {
        void onResult(String addressLine);
    }

    public interface GeocodeDetailCallback {
        void onResult(String addressLine, String city);
    }

    public interface ForwardGeocodeCallback {
        void onResult(double lat, double lng, String formattedAddress);
        void onNotFound();
    }

    private static final ExecutorService GEOCODER_EXECUTOR = Executors.newSingleThreadExecutor();
    private static Handler mainHandler;

    private MapUtil() {
    }

    private static Handler getMainHandler() {
        if (mainHandler == null) {
            mainHandler = new Handler(Looper.getMainLooper());
        }
        return mainHandler;
    }

    public static LatLng getIndiaCenter() {
        return new LatLng(INDIA_CENTER_LAT, INDIA_CENTER_LNG);
    }

    /**
     * Checks whether coordinates fall within India geographic bounds (lat 6..38, lng 68..98).
     */
    public static boolean isWithinIndiaBounds(double lat, double lng) {
        return lat >= 6.0 && lat <= 38.0 && lng >= 68.0 && lng <= 98.0;
    }

    /**
     * Calculates straight-line distance in kilometers between two coordinates.
     */
    public static double calculateDistanceKm(double startLat, double startLng,
                                             double endLat, double endLng) {
        if ((startLat == 0.0 && startLng == 0.0) || (endLat == 0.0 && endLng == 0.0)) {
            return -1.0;
        }
        double earthRadiusKm = 6371.0;
        double dLat = Math.toRadians(endLat - startLat);
        double dLng = Math.toRadians(endLng - startLng);
        double a = Math.sin(dLat / 2.0) * Math.sin(dLat / 2.0)
                + Math.cos(Math.toRadians(startLat)) * Math.cos(Math.toRadians(endLat))
                * Math.sin(dLng / 2.0) * Math.sin(dLng / 2.0);
        double c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));
        return earthRadiusKm * c;
    }

    /**
     * Formats distance cleanly as meters (< 1 km) or kilometers (e.g., "2.4 km away").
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

    public static void reverseGeocode(Context context, double lat, double lng, GeocodeCallback callback) {
        reverseGeocodeWithCity(context, lat, lng, (addressLine, city) -> {
            if (callback != null) {
                callback.onResult(addressLine);
            }
        });
    }

    /**
     * Reverse geocodes coordinates into formatted street address and city name.
     */
    public static void reverseGeocodeWithCity(Context context,
                                              double lat,
                                              double lng,
                                              GeocodeDetailCallback callback) {
        if (context == null || callback == null) {
            return;
        }
        Geocoder geocoder = new Geocoder(context.getApplicationContext(), new Locale("en", "IN"));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(lat, lng, 1, addresses -> {
                String formatted = extractAddressLine(addresses);
                String city = extractCityName(addresses);
                getMainHandler().post(() -> callback.onResult(formatted, city));
            });
        } else {
            GEOCODER_EXECUTOR.execute(() -> {
                String formatted = "";
                String city = "";
                try {
                    @SuppressWarnings("deprecation")
                    List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);
                    formatted = extractAddressLine(addresses);
                    city = extractCityName(addresses);
                } catch (IOException ignored) {
                }
                final String finalAddr = formatted;
                final String finalCity = city;
                getMainHandler().post(() -> callback.onResult(finalAddr, finalCity));
            });
        }
    }

    /**
     * Forward geocodes a text query into coordinates and address, biasing towards India
     * when a city/area name is entered without country.
     */
    public static void searchAddress(Context context, String query, ForwardGeocodeCallback callback) {
        if (context == null || callback == null || query == null || query.trim().isEmpty()) {
            return;
        }
        String trimmed = query.trim();
        String biasedQuery = trimmed.toLowerCase(Locale.US).contains("india")
                ? trimmed : trimmed + ", India";

        Geocoder geocoder = new Geocoder(context.getApplicationContext(), new Locale("en", "IN"));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocationName(biasedQuery, 1, addresses -> {
                if (addresses != null && !addresses.isEmpty()) {
                    getMainHandler().post(() -> dispatchForwardResult(addresses, callback));
                } else {
                    geocoder.getFromLocationName(trimmed, 1, fallbackAddresses ->
                            getMainHandler().post(() -> dispatchForwardResult(fallbackAddresses, callback)));
                }
            });
        } else {
            GEOCODER_EXECUTOR.execute(() -> {
                List<Address> addresses = null;
                try {
                    @SuppressWarnings("deprecation")
                    List<Address> fetched = geocoder.getFromLocationName(biasedQuery, 1);
                    if ((fetched == null || fetched.isEmpty()) && !biasedQuery.equals(trimmed)) {
                        @SuppressWarnings("deprecation")
                        List<Address> fallback = geocoder.getFromLocationName(trimmed, 1);
                        fetched = fallback;
                    }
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

    private static String extractCityName(List<Address> addresses) {
        if (addresses != null && !addresses.isEmpty()) {
            Address addr = addresses.get(0);
            if (addr.getLocality() != null && !addr.getLocality().trim().isEmpty()) {
                return addr.getLocality().trim();
            }
            if (addr.getSubAdminArea() != null && !addr.getSubAdminArea().trim().isEmpty()) {
                return addr.getSubAdminArea().trim();
            }
            if (addr.getAdminArea() != null && !addr.getAdminArea().trim().isEmpty()) {
                return addr.getAdminArea().trim();
            }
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
