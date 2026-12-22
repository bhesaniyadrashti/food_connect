package com.foodconnect.app.utils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.foodconnect.app.models.AppNotification;
import com.foodconnect.app.models.Donation;
import com.google.firebase.Timestamp;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Configurable urgency & expiry classifier for food donations and notification category filtering.
 *
 * Tiers (computed dynamically from expiryTime / pickupDeadline / isUrgent vs current time):
 * - EXPIRED: remaining <= 0 or status == "Expired"
 * - CRITICAL: 0 < remaining < 3 hours
 * - URGENT: 3–12 hours remaining, OR donor marked `isUrgent`, OR pickupDeadline <= 12h
 * - EXPIRING_SOON: 12–24 hours remaining
 * - NORMAL: > 24 hours remaining (and not explicitly marked urgent)
 */
public final class ExpiryClassifier {

    public static final String TIER_NORMAL = "NORMAL";
    public static final String TIER_EXPIRING_SOON = "EXPIRING_SOON";
    public static final String TIER_URGENT = "URGENT";
    public static final String TIER_CRITICAL = "CRITICAL";
    public static final String TIER_EXPIRED = "EXPIRED";

    // Notification categories for NotificationsActivity
    public static final String NOTIF_CAT_ALL = "ALL";
    public static final String NOTIF_CAT_URGENT = "URGENT_FOOD";
    public static final String NOTIF_CAT_EXPIRING_SOON = "EXPIRING_SOON";
    public static final String NOTIF_CAT_REQUESTS = "REQUESTS";
    public static final String NOTIF_CAT_ACCEPTED_REJECTED = "ACCEPTED_REJECTED";
    public static final String NOTIF_CAT_PICKUP_UPDATES = "PICKUP_UPDATES";
    public static final String NOTIF_CAT_COMPLETED = "COMPLETED";
    public static final String NOTIF_CAT_SYSTEM_ADMIN = "SYSTEM_ADMIN";

    public static final class Thresholds {
        public final long criticalMaxMs;
        public final long urgentMaxMs;
        public final long expiringSoonMaxMs;

        public Thresholds(long criticalMaxMs, long urgentMaxMs, long expiringSoonMaxMs) {
            this.criticalMaxMs = criticalMaxMs;
            this.urgentMaxMs = urgentMaxMs;
            this.expiringSoonMaxMs = expiringSoonMaxMs;
        }
    }

    public static final Thresholds DEFAULT = new Thresholds(
            TimeUnit.HOURS.toMillis(3),
            TimeUnit.HOURS.toMillis(12),
            TimeUnit.HOURS.toMillis(24)
    );

    private ExpiryClassifier() {
    }

    @NonNull
    public static String classify(@Nullable Donation d, long nowMs) {
        return classify(d, nowMs, DEFAULT);
    }

    @NonNull
    public static String classify(@Nullable Donation d, long nowMs, @NonNull Thresholds t) {
        if (d == null) {
            return TIER_EXPIRED;
        }
        if (Constants.STATUS_EXPIRED.equals(d.getStatus())) {
            return TIER_EXPIRED;
        }
        Timestamp expiry = d.getExpiryTime();
        long expiryMs = expiry != null ? expiry.toDate().getTime() : 0L;
        if (expiryMs > 0L && expiryMs <= nowMs) {
            return TIER_EXPIRED;
        }
        long remainingMs = expiryMs > 0L ? (expiryMs - nowMs) : Long.MAX_VALUE;
        if (remainingMs < t.criticalMaxMs) {
            return TIER_CRITICAL;
        }

        Timestamp deadline = d.getPickupDeadline();
        long pickupRemaining = deadline != null ? (deadline.toDate().getTime() - nowMs) : Long.MAX_VALUE;
        boolean shortPickupWindow = pickupRemaining > 0L && pickupRemaining <= t.urgentMaxMs;

        if (remainingMs <= t.urgentMaxMs || d.isUrgent() || shortPickupWindow) {
            return TIER_URGENT;
        }
        if (remainingMs <= t.expiringSoonMaxMs) {
            return TIER_EXPIRING_SOON;
        }
        return TIER_NORMAL;
    }

    public static boolean isExpiredAt(@Nullable Donation d, long nowMs) {
        return TIER_EXPIRED.equals(classify(d, nowMs));
    }

    /**
     * Returns true when a donation can currently appear under active/available food discovery and accept requests.
     */
    public static boolean isEligibleActive(@Nullable Donation d, long nowMs) {
        if (d == null) {
            return false;
        }
        String st = d.getStatus();
        if (Constants.STATUS_COMPLETED.equals(st)
                || Constants.STATUS_CANCELLED.equals(st)
                || Constants.STATUS_EXPIRED.equals(st)
                || Constants.STATUS_FULLY_RESERVED.equals(st)) {
            return false;
        }
        if (d.getEffectiveAvailableQuantity() <= 0) {
            return false;
        }
        return !isExpiredAt(d, nowMs);
    }

    @NonNull
    public static String getTierDisplayLabel(@NonNull String tier) {
        switch (tier) {
            case TIER_CRITICAL:
                return "Critical (< 3h)";
            case TIER_URGENT:
                return "Urgent Food";
            case TIER_EXPIRING_SOON:
                return "Expiring Soon";
            case TIER_EXPIRED:
                return "Expired";
            case TIER_NORMAL:
            default:
                return "Normal Food";
        }
    }

    @NonNull
    public static String getRemainingTimeLabel(@Nullable Timestamp expiryTime, long nowMs) {
        if (expiryTime == null) {
            return "";
        }
        long diffMs = expiryTime.toDate().getTime() - nowMs;
        if (diffMs <= 0L) {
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
        return Math.max(1L, minutes) + "m left";
    }

    /**
     * Generates a deterministic, idempotent notification document ID preventing repeated duplicate alerts
     * for the same donation and expiry event.
     */
    @NonNull
    public static String buildDeterministicEventKey(@NonNull String eventTag,
                                                    @NonNull String donationId,
                                                    @NonNull String recipientUid) {
        return (eventTag + "_" + donationId + "_" + recipientUid).replaceAll("[^A-Za-z0-9_-]", "_");
    }

    @NonNull
    public static List<AppNotification> filterNotificationsByCategory(
            @Nullable List<AppNotification> input,
            @NonNull String category) {
        List<AppNotification> result = new ArrayList<>();
        if (input == null || input.isEmpty()) {
            return result;
        }
        if (NOTIF_CAT_ALL.equals(category)) {
            result.addAll(input);
            return result;
        }
        for (AppNotification n : input) {
            if (n != null && matchesNotificationCategory(n, category)) {
                result.add(n);
            }
        }
        return result;
    }

    public static boolean matchesNotificationCategory(@NonNull AppNotification n, @NonNull String category) {
        String type = n.getType() != null ? n.getType() : "";
        String title = n.getTitle() != null ? n.getTitle().toLowerCase(Locale.getDefault()) : "";

        switch (category) {
            case NOTIF_CAT_URGENT:
                return Constants.NOTIF_TYPE_URGENT_EXPIRY.equals(type)
                        || Constants.NOTIF_TYPE_CRITICAL_EXPIRY.equals(type);
            case NOTIF_CAT_EXPIRING_SOON:
                return Constants.NOTIF_TYPE_EXPIRY_SOON.equals(type)
                        || Constants.NOTIF_TYPE_FOOD_EXPIRED.equals(type)
                        || Constants.NOTIF_TYPE_CRITICAL_EXPIRY.equals(type);
            case NOTIF_CAT_REQUESTS:
                return Constants.NOTIF_TYPE_FOOD_REQUEST.equals(type);
            case NOTIF_CAT_ACCEPTED_REJECTED:
                return Constants.NOTIF_TYPE_REQUEST_ACCEPTED.equals(type)
                        || Constants.NOTIF_TYPE_REQUEST_REJECTED.equals(type)
                        || Constants.NOTIF_TYPE_DONATION_ACCEPTED.equals(type);
            case NOTIF_CAT_PICKUP_UPDATES:
                return Constants.NOTIF_TYPE_DONATION_STATUS.equals(type) && !title.contains("completed");
            case NOTIF_CAT_COMPLETED:
                return Constants.NOTIF_TYPE_REVIEW_RECEIVED.equals(type)
                        || (Constants.NOTIF_TYPE_DONATION_STATUS.equals(type) && title.contains("completed"));
            case NOTIF_CAT_SYSTEM_ADMIN:
                return Constants.NOTIF_TYPE_ADMIN_BROADCAST.equals(type)
                        || Constants.NOTIF_TYPE_NGO_APPROVAL.equals(type)
                        || Constants.NOTIF_TYPE_VERIFICATION_UPDATE.equals(type);
            case NOTIF_CAT_ALL:
            default:
                return true;
        }
    }
}
