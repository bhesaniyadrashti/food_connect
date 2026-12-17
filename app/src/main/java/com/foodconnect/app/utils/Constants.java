package com.foodconnect.app.utils;

/**
 * Application-wide constants for Firestore collections, user roles,
 * donation statuses, storage paths, and intent extras.
 */
public final class Constants {

    private Constants() {
        // Prevent instantiation
    }

    // Firestore Collections
    public static final String COLLECTION_USERS = "users";
    public static final String COLLECTION_DONATIONS = "donations";
    public static final String COLLECTION_NOTIFICATIONS = "notifications";
    public static final String COLLECTION_REPORTS = "reports";
    public static final String COLLECTION_BROADCASTS = "broadcasts";

    // Notification Types & Channels
    public static final String CHANNEL_ID_GENERAL = "foodconnect_general_channel";
    public static final String NOTIF_TYPE_NEW_DONATION = "NEW_DONATION";
    public static final String NOTIF_TYPE_DONATION_ACCEPTED = "DONATION_ACCEPTED";
    public static final String NOTIF_TYPE_DONATION_STATUS = "DONATION_STATUS";
    public static final String NOTIF_TYPE_NGO_APPROVAL = "NGO_APPROVAL";
    public static final String NOTIF_TYPE_ADMIN_BROADCAST = "ADMIN_BROADCAST";

    // User Roles
    public static final String ROLE_DONOR = "DONOR";
    public static final String ROLE_NGO = "NGO";
    public static final String ROLE_RECEIVER = "RECEIVER";
    public static final String ROLE_ADMIN = "ADMIN";

    // Donation Statuses
    public static final String STATUS_AVAILABLE = "Available";
    public static final String STATUS_ACCEPTED = "Accepted";
    public static final String STATUS_PICKED_UP = "Picked Up";
    public static final String STATUS_COMPLETED = "Completed";
    public static final String STATUS_EXPIRED = "Expired";
    public static final String STATUS_CANCELLED = "Cancelled";

    // Food Types
    public static final String FOOD_TYPE_VEG = "Veg";
    public static final String FOOD_TYPE_NON_VEG = "Non-Veg";

    // Intent Extras
    public static final String EXTRA_ACCOUNT_STATE = "extra_account_state";
    public static final String EXTRA_REJECTION_REASON = "extra_rejection_reason";
    public static final String STATE_PENDING_NGO = "state_pending_ngo";
    public static final String STATE_REJECTED_NGO = "state_rejected_ngo";
    public static final String STATE_BLOCKED = "state_blocked";
    public static final String EXTRA_DONATION_ID = "extra_donation_id";
    public static final String EXTRA_TARGET_SCREEN = "extra_target_screen";
    public static final String EXTRA_DEEP_LINK_TYPE = "extra_deep_link_type";
    public static final String EXTRA_DEEP_LINK_DONATION_ID = "extra_deep_link_donation_id";
    public static final String EXTRA_LATITUDE = "extra_latitude";
    public static final String EXTRA_LONGITUDE = "extra_longitude";
    public static final String EXTRA_ADDRESS = "extra_address";

    // Broadcast Target Groups (matches Cloud Function `onBroadcastCreated`)
    public static final String BROADCAST_TARGET_ALL = "ALL";
    public static final String BROADCAST_TARGET_DONOR = "DONOR";
    public static final String BROADCAST_TARGET_NGO = "NGO";
    public static final String BROADCAST_TARGET_RECEIVER = "RECEIVER";

    // SharedPreferences Keys
    public static final String PREF_NAME = "foodconnect_prefs";
    public static final String KEY_ONBOARDING_DONE = "onboarding_done";
    public static final String KEY_USER_ROLE = "cached_user_role";

    // Click debounce interval (ms)
    public static final long CLICK_DEBOUNCE_MS = 800L;
}
