package com.foodconnect.app.utils;

import com.google.firebase.Timestamp;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Date and time formatting and expiry calculation utilities.
 */
public final class DateUtil {

    private static final String FORMAT_DATE_TIME = "dd MMM yyyy, hh:mm a";
    private static final String FORMAT_SHORT_DATE = "dd MMM, hh:mm a";

    private DateUtil() {
    }

    public static String formatTimestamp(Timestamp timestamp) {
        if (timestamp == null) {
            return "";
        }
        return formatMillis(timestamp.toDate().getTime());
    }

    public static String formatMillis(long millis) {
        if (millis <= 0L) {
            return "";
        }
        SimpleDateFormat sdf = new SimpleDateFormat(FORMAT_DATE_TIME, Locale.getDefault());
        return sdf.format(new Date(millis));
    }

    public static String formatShortMillis(long millis) {
        if (millis <= 0L) {
            return "";
        }
        SimpleDateFormat sdf = new SimpleDateFormat(FORMAT_SHORT_DATE, Locale.getDefault());
        return sdf.format(new Date(millis));
    }

    public static boolean isExpired(Timestamp expiryTime) {
        if (expiryTime == null) {
            return false;
        }
        return expiryTime.toDate().getTime() <= System.currentTimeMillis();
    }

    /**
     * Returns true if the donation is not expired yet and will expire within the urgent window (2 hours).
     */
    public static boolean isExpiringSoon(Timestamp expiryTime) {
        if (expiryTime == null) {
            return false;
        }
        long remaining = expiryTime.toDate().getTime() - System.currentTimeMillis();
        return remaining > 0 && remaining <= Constants.URGENT_EXPIRY_WINDOW_MS;
    }

    /**
     * Returns true if the item was created within the last 24 hours.
     */
    public static boolean isNewlyAdded(Timestamp createdAt) {
        if (createdAt == null) {
            return false;
        }
        long ageMs = System.currentTimeMillis() - createdAt.toDate().getTime();
        return ageMs >= 0 && ageMs <= TimeUnit.HOURS.toMillis(24);
    }

    /**
     * Returns a human-readable relative string such as "Just now", "15m ago", "2h ago", or date.
     */
    public static String getRelativeTimeAgo(Timestamp timestamp) {
        if (timestamp == null) {
            return "";
        }
        long diffMs = System.currentTimeMillis() - timestamp.toDate().getTime();
        if (diffMs < 0) {
            return formatShortMillis(timestamp.toDate().getTime());
        }
        long minutes = TimeUnit.MILLISECONDS.toMinutes(diffMs);
        if (minutes < 1) {
            return "Just now";
        }
        if (minutes < 60) {
            return minutes + "m ago";
        }
        long hours = TimeUnit.MILLISECONDS.toHours(diffMs);
        if (hours < 24) {
            return hours + "h ago";
        }
        long days = TimeUnit.MILLISECONDS.toDays(diffMs);
        if (days < 7) {
            return days + "d ago";
        }
        return formatShortMillis(timestamp.toDate().getTime());
    }

    /**
     * Returns a concise remaining time string until expiry, e.g., "2h 15m left" or "Expired".
     */
    public static String getRemainingTimeLabel(Timestamp expiryTime) {
        if (expiryTime == null) {
            return "";
        }
        long diffMs = expiryTime.toDate().getTime() - System.currentTimeMillis();
        if (diffMs <= 0) {
            return "Expired";
        }
        long hours = TimeUnit.MILLISECONDS.toHours(diffMs);
        long minutes = TimeUnit.MILLISECONDS.toMinutes(diffMs) % 60;
        if (hours >= 24) {
            long days = hours / 24;
            return days + "d " + (hours % 24) + "h left";
        }
        if (hours > 0) {
            return hours + "h " + minutes + "m left";
        }
        return Math.max(1, minutes) + "m left";
    }
}
