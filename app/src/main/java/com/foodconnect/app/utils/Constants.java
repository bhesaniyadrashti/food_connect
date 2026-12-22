package com.foodconnect.app.utils;

/**
 * Application-wide constants for Firestore collections, user roles,
 * donation/request statuses, food categories, units, badges, and intent extras.
 */
public final class Constants {

    private Constants() {
        // Prevent instantiation
    }

    // Firestore Collections
    public static final String COLLECTION_USERS = "users";
    public static final String COLLECTION_DONATIONS = "donations";
    public static final String COLLECTION_FOOD_REQUESTS = "foodRequests";
    public static final String COLLECTION_NOTIFICATIONS = "notifications";
    public static final String COLLECTION_REVIEWS = "reviews";
    public static final String COLLECTION_VERIFICATION_REQUESTS = "verificationRequests";
    public static final String COLLECTION_REPORTS = "reports";
    public static final String COLLECTION_BROADCASTS = "broadcasts";

    // Notification Types & Channels
    public static final String CHANNEL_ID_GENERAL = "foodconnect_general_channel";
    public static final String NOTIF_TYPE_NEW_DONATION = "NEW_DONATION";
    public static final String NOTIF_TYPE_EXPIRY_SOON = "EXPIRY_SOON";
    public static final String NOTIF_TYPE_URGENT_EXPIRY = "URGENT_EXPIRY";
    public static final String NOTIF_TYPE_CRITICAL_EXPIRY = "CRITICAL_EXPIRY";
    public static final String NOTIF_TYPE_FOOD_EXPIRED = "FOOD_EXPIRED";
    public static final String NOTIF_TYPE_FOOD_REQUEST = "FOOD_REQUEST";
    public static final String NOTIF_TYPE_REQUEST_ACCEPTED = "REQUEST_ACCEPTED";
    public static final String NOTIF_TYPE_REQUEST_REJECTED = "REQUEST_REJECTED";
    public static final String NOTIF_TYPE_DONATION_ACCEPTED = "DONATION_ACCEPTED";
    public static final String NOTIF_TYPE_DONATION_STATUS = "DONATION_STATUS";
    public static final String NOTIF_TYPE_NGO_APPROVAL = "NGO_APPROVAL";
    public static final String NOTIF_TYPE_VERIFICATION_UPDATE = "VERIFICATION_UPDATE";
    public static final String NOTIF_TYPE_REVIEW_RECEIVED = "REVIEW_RECEIVED";
    public static final String NOTIF_TYPE_ADMIN_BROADCAST = "ADMIN_BROADCAST";

    // User Roles
    public static final String ROLE_DONOR = "DONOR";
    public static final String ROLE_NGO = "NGO";
    public static final String ROLE_RECEIVER = "RECEIVER";
    public static final String ROLE_ADMIN = "ADMIN";

    // Donor Types
    public static final String DONOR_TYPE_INDIVIDUAL = "INDIVIDUAL";
    public static final String DONOR_TYPE_BUSINESS = "BUSINESS";

    // Verification Statuses & Badges
    public static final String VERIFICATION_NONE = "NONE";
    public static final String VERIFICATION_PENDING = "PENDING";
    public static final String VERIFICATION_APPROVED = "APPROVED";
    public static final String VERIFICATION_REJECTED = "REJECTED";
    public static final String VERIFICATION_MORE_INFO = "MORE_INFO_REQUIRED";

    // Notification Priorities
    public static final String NOTIF_PRIORITY_HIGH = "HIGH";
    public static final String NOTIF_PRIORITY_NORMAL = "NORMAL";

    public static final String BADGE_VERIFIED_INDIVIDUAL = "Verified Individual Donor";
    public static final String BADGE_VERIFIED_RESTAURANT = "Verified Restaurant";
    public static final String BADGE_VERIFIED_HOTEL = "Verified Hotel";
    public static final String BADGE_VERIFIED_NGO = "Verified NGO";
    public static final String BADGE_TRUSTED_PARTNER = "Trusted Food Partner";

    // Donation Tracking Statuses (10 full lifecycle states)
    public static final String STATUS_AVAILABLE = "Available";
    public static final String STATUS_REQUEST_RECEIVED = "Request Received";
    public static final String STATUS_PARTIALLY_RESERVED = "Partially Reserved";
    public static final String STATUS_FULLY_RESERVED = "Fully Reserved";
    public static final String STATUS_ACCEPTED = "Accepted";
    public static final String STATUS_PICKUP_SCHEDULED = "Pickup Scheduled";
    public static final String STATUS_PICKED_UP = "Picked Up";
    public static final String STATUS_HANDED_OVER = "Handed Over";
    public static final String STATUS_COMPLETED = "Completed";
    public static final String STATUS_EXPIRED = "Expired";
    public static final String STATUS_CANCELLED = "Cancelled";

    // Food Request Statuses
    public static final String REQ_STATUS_PENDING = "Pending";
    public static final String REQ_STATUS_ACCEPTED = "Accepted";
    public static final String REQ_STATUS_REJECTED = "Rejected";
    public static final String REQ_STATUS_PICKUP_SCHEDULED = "Pickup Scheduled";
    public static final String REQ_STATUS_PICKED_UP = "Picked Up";
    public static final String REQ_STATUS_HANDED_OVER = "Handed Over";
    public static final String REQ_STATUS_AWAITING_CONFIRMATION = "Awaiting Receiver Confirmation";
    public static final String REQ_STATUS_COMPLETED = "Completed";
    public static final String REQ_STATUS_CANCELLED = "Cancelled";
    public static final String REQ_STATUS_UNAVAILABLE = "Unavailable";
    public static final String REQ_STATUS_EXPIRED = "Expired";

    // Food Types
    public static final String FOOD_TYPE_VEG = "Veg";
    public static final String FOOD_TYPE_NON_VEG = "Non-Veg";

    // Food Categories (supports all 10 categories requested for discovery & demo dataset)
    public static final String[] FOOD_CATEGORIES = {
            "Rice and meals",
            "Roti and chapati",
            "Vegetables",
            "Fruits",
            "Bakery products",
            "Snacks",
            "Packed food",
            "Sweets",
            "Dairy products",
            "Other food",
            "Cooked Meals"
    };

    // Quantity Units
    public static final String[] QUANTITY_UNITS = {
            "Plates",
            "Meals",
            "Packets",
            "Kilograms",
            "Grams",
            "Boxes",
            "Pieces",
            "Dishes"
    };

    // Business Types
    public static final String[] BUSINESS_TYPES = {
            "Restaurant",
            "Hotel",
            "Cafe",
            "Bakery",
            "Catering service",
            "Sweet shop",
            "Grocery store",
            "Food manufacturer",
            "Event organizer",
            "Other"
    };

    // Intent Extras
    public static final String EXTRA_ACCOUNT_STATE = "extra_account_state";
    public static final String EXTRA_REJECTION_REASON = "extra_rejection_reason";
    public static final String STATE_PENDING_NGO = "state_pending_ngo";
    public static final String STATE_REJECTED_NGO = "state_rejected_ngo";
    public static final String STATE_BLOCKED = "state_blocked";
    public static final String EXTRA_DONATION_ID = "extra_donation_id";
    public static final String EXTRA_REQUEST_ID = "extra_request_id";
    public static final String EXTRA_USER_ID = "extra_user_id";
    public static final String EXTRA_TARGET_SCREEN = "extra_target_screen";
    public static final String EXTRA_DEEP_LINK_TYPE = "extra_deep_link_type";
    public static final String EXTRA_DEEP_LINK_DONATION_ID = "extra_deep_link_donation_id";
    public static final String EXTRA_LATITUDE = "extra_latitude";
    public static final String EXTRA_LONGITUDE = "extra_longitude";
    public static final String EXTRA_ADDRESS = "extra_address";

    // Broadcast Target Groups
    public static final String BROADCAST_TARGET_ALL = "ALL";
    public static final String BROADCAST_TARGET_DONOR = "DONOR";
    public static final String BROADCAST_TARGET_NGO = "NGO";
    public static final String BROADCAST_TARGET_RECEIVER = "RECEIVER";

    // SharedPreferences Keys
    public static final String PREF_NAME = "foodconnect_prefs";
    public static final String KEY_ONBOARDING_DONE = "onboarding_done";
    public static final String KEY_USER_ROLE = "cached_user_role";

    // Expiry urgency threshold (2 hours)
    public static final long URGENT_EXPIRY_WINDOW_MS = 2L * 60L * 60L * 1000L;

    // Click debounce interval (ms)
    public static final long CLICK_DEBOUNCE_MS = 800L;

    /**
     * Converts raw Firestore role codes into clear user-facing role labels.
     * Never confuses RECEIVER with NGO or Donor with Collector.
     */
    public static String formatRoleDisplay(String role, String donorType) {
        if (ROLE_RECEIVER.equals(role) || "Individual Receiver".equalsIgnoreCase(role)) {
            return "Individual Receiver";
        }
        if (ROLE_NGO.equals(role)) {
            return "NGO";
        }
        if (ROLE_DONOR.equals(role) || "Business Donor".equalsIgnoreCase(role) || "Individual Donor".equalsIgnoreCase(role)) {
            if (DONOR_TYPE_BUSINESS.equalsIgnoreCase(donorType)
                    || "Business Donor".equalsIgnoreCase(donorType)
                    || "Business Donor".equalsIgnoreCase(role)) {
                return "Business Donor";
            }
            if (DONOR_TYPE_INDIVIDUAL.equalsIgnoreCase(donorType)
                    || "Individual Donor".equalsIgnoreCase(donorType)
                    || "Individual Donor".equalsIgnoreCase(role)) {
                return "Individual Donor";
            }
            return "Donor";
        }
        if (ROLE_ADMIN.equals(role)) {
            return "Admin";
        }
        return role != null && !role.trim().isEmpty() ? role : "User";
    }
}
