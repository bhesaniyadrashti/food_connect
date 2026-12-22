package com.foodconnect.app.repositories;

import androidx.annotation.NonNull;

import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.ExpiryClassifier;
import com.foodconnect.app.utils.MapUtil;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spark (free-tier) distributed coordinator that inspects observed or scheduled-scan donations,
 * evaluates ExpiryClassifier tiers, transitions overdue donations cleanly without deleting history,
 * closes stale pending requests, and emits idempotent eventKey notifications to eligible Collectors and Donors.
 */
public class UrgentExpiryCoordinator {

    private static final double NOTIFY_RADIUS_KM = 25.0;
    private static final Set<String> IN_FLIGHT_EVENTS = Collections.newSetFromMap(new ConcurrentHashMap<>());

    private final FirebaseFirestore firestore;
    private final NotificationRepository notificationRepository;

    public UrgentExpiryCoordinator() {
        this.firestore = FirebaseFirestore.getInstance();
        this.notificationRepository = new NotificationRepository();
    }

    /**
     * Scans active non-terminal donations in Firestore once (invoked from JobScheduler / dashboard load).
     */
    public void scanActiveDonationsOnce() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            return;
        }
        firestore.collection(Constants.COLLECTION_DONATIONS)
                .limit(200)
                .get()
                .addOnSuccessListener(snaps -> {
                    for (DocumentSnapshot doc : snaps.getDocuments()) {
                        Donation d = doc.toObject(Donation.class);
                        if (d != null) {
                            d.setId(doc.getId());
                            evaluateAndDispatch(d);
                        }
                    }
                });
    }

    /**
     * Evaluates a donation's urgency / expiry state and triggers at-most-once lifecycle transitions and alerts.
     */
    public void evaluateAndDispatch(@NonNull Donation d) {
        if (d.getId() == null || d.getId().isEmpty()) {
            return;
        }
        String status = d.getStatus();
        if (Constants.STATUS_COMPLETED.equals(status) || Constants.STATUS_CANCELLED.equals(status)) {
            return;
        }

        long nowMs = System.currentTimeMillis();
        String tier = ExpiryClassifier.classify(d, nowMs);

        if (ExpiryClassifier.TIER_EXPIRED.equals(tier)) {
            if (!Constants.STATUS_EXPIRED.equals(status) || !d.isExpiredAlertSent()) {
                expireDonationAndPendingRequests(d);
            }
            return;
        }

        if (d.getEffectiveAvailableQuantity() <= 0 || Constants.STATUS_FULLY_RESERVED.equals(status)) {
            return;
        }

        String remaining = ExpiryClassifier.getRemainingTimeLabel(d.getExpiryTime(), nowMs);
        String donorName = d.getDonorDisplayName() != null && !d.getDonorDisplayName().isEmpty()
                ? d.getDonorDisplayName() : "Donor";
        String city = d.getCity() != null && !d.getCity().isEmpty() ? d.getCity() : "your area";

        if (ExpiryClassifier.TIER_CRITICAL.equals(tier) && !d.isCriticalAlertSent()) {
            String guardKey = "crit_" + d.getId();
            if (IN_FLIGHT_EVENTS.add(guardKey)) {
                d.setCriticalAlertSent(true);
                Map<String, Object> updates = new HashMap<>();
                updates.put("criticalAlertSent", true);
                updates.put("urgentAlertSent", true);
                updates.put("expiringSoonAlertSent", true);
                updates.put("updatedAt", Timestamp.now());
                firestore.collection(Constants.COLLECTION_DONATIONS).document(d.getId()).update(updates);

                dispatchTierNotifications(
                        d,
                        "crit",
                        "Critical Expiry Alert!",
                        "Critical! Only " + remaining + " remain before \"" + d.getTitle()
                                + "\" (" + d.getEffectiveAvailableQuantity() + " " + d.getEffectiveUnit()
                                + ") from " + donorName + " (" + city + ") expires.",
                        Constants.NOTIF_TYPE_CRITICAL_EXPIRY,
                        Constants.NOTIF_PRIORITY_HIGH,
                        "Critical: Food Expiring Soon",
                        "Your \"" + d.getTitle() + "\" donation expires in " + remaining
                                + " with " + d.getEffectiveAvailableQuantity() + " " + d.getEffectiveUnit() + " remaining."
                );
            }
        } else if (ExpiryClassifier.TIER_URGENT.equals(tier) && !d.isUrgentAlertSent()) {
            String guardKey = "urg_" + d.getId();
            if (IN_FLIGHT_EVENTS.add(guardKey)) {
                d.setUrgentAlertSent(true);
                Map<String, Object> updates = new HashMap<>();
                updates.put("urgentAlertSent", true);
                updates.put("expiringSoonAlertSent", true);
                updates.put("updatedAt", Timestamp.now());
                firestore.collection(Constants.COLLECTION_DONATIONS).document(d.getId()).update(updates);

                dispatchTierNotifications(
                        d,
                        "urgent",
                        "New Urgent Food Available",
                        "Urgent! Fresh food \"" + d.getTitle() + "\" ("
                                + d.getEffectiveAvailableQuantity() + " " + d.getEffectiveUnit()
                                + ") from " + donorName + " is available near you in " + city
                                + ". " + remaining + " remaining to collect it.",
                        Constants.NOTIF_TYPE_URGENT_EXPIRY,
                        Constants.NOTIF_PRIORITY_HIGH,
                        "Urgent Pickup Alert Active",
                        "Your donation \"" + d.getTitle() + "\" is now marked Urgent ("
                                + remaining + " remaining) to prioritize nearby collection."
                );
            }
        } else if (ExpiryClassifier.TIER_EXPIRING_SOON.equals(tier) && !d.isExpiringSoonAlertSent()) {
            String guardKey = "soon_" + d.getId();
            if (IN_FLIGHT_EVENTS.add(guardKey)) {
                d.setExpiringSoonAlertSent(true);
                Map<String, Object> updates = new HashMap<>();
                updates.put("expiringSoonAlertSent", true);
                updates.put("updatedAt", Timestamp.now());
                firestore.collection(Constants.COLLECTION_DONATIONS).document(d.getId()).update(updates);

                dispatchTierNotifications(
                        d,
                        "expsoon",
                        "Food Expiring Soon",
                        "Food donation from " + donorName + " (\"" + d.getTitle() + "\" in " + city
                                + ") is expiring soon (" + remaining + "). Please check availability.",
                        Constants.NOTIF_TYPE_EXPIRY_SOON,
                        Constants.NOTIF_PRIORITY_NORMAL,
                        "Food Approaching Expiry",
                        "Your \"" + d.getTitle() + "\" donation ("
                                + d.getEffectiveAvailableQuantity() + " " + d.getEffectiveUnit()
                                + " remaining) is expiring soon (" + remaining + ")."
                );
            }
        }
    }

    /**
     * Marks an overdue donation Expired without deleting it, moves any Pending requests to Expired,
     * and notifies affected requesters and the donor using deterministic dedupe keys.
     */
    public void expireDonationAndPendingRequests(@NonNull Donation d) {
        if (d.getId() == null || d.getId().isEmpty()) {
            return;
        }
        String st = d.getStatus();
        if (Constants.STATUS_COMPLETED.equals(st) || Constants.STATUS_CANCELLED.equals(st)) {
            return;
        }
        String guardKey = "exp_" + d.getId();
        if (!IN_FLIGHT_EVENTS.add(guardKey)) {
            return;
        }

        d.setStatus(Constants.STATUS_EXPIRED);
        d.setExpiredAlertSent(true);
        DocumentReference donRef = firestore.collection(Constants.COLLECTION_DONATIONS).document(d.getId());
        Map<String, Object> donUpdates = new HashMap<>();
        donUpdates.put("status", Constants.STATUS_EXPIRED);
        donUpdates.put("expiredAlertSent", true);
        donUpdates.put("updatedAt", Timestamp.now());
        donRef.update(donUpdates);

        String donorName = d.getDonorDisplayName() != null && !d.getDonorDisplayName().isEmpty()
                ? d.getDonorDisplayName() : "Donor";
        if (d.getDonorId() != null && !d.getDonorId().isEmpty()) {
            String donorTitle = d.getCompletedQuantity() == 0
                    ? "Donation Expired Uncollected"
                    : "Donation Window Expired";
            String donorMsg = d.getCompletedQuantity() == 0
                    ? "Your \"" + d.getTitle() + "\" donation expired without being collected. History is preserved."
                    : "Remaining portions of \"" + d.getTitle() + "\" have now expired.";
            notificationRepository.saveInAppNotification(
                    d.getDonorId(),
                    donorTitle,
                    donorMsg,
                    Constants.NOTIF_TYPE_FOOD_EXPIRED,
                    d.getId(),
                    "",
                    ExpiryClassifier.buildDeterministicEventKey("exp_donor", d.getId(), d.getDonorId()),
                    Constants.NOTIF_PRIORITY_NORMAL
            );
        }

        firestore.collection(Constants.COLLECTION_FOOD_REQUESTS)
                .whereEqualTo("donationId", d.getId())
                .get()
                .addOnSuccessListener(snaps -> {
                    Timestamp now = Timestamp.now();
                    for (DocumentSnapshot reqDoc : snaps.getDocuments()) {
                        FoodRequest req = reqDoc.toObject(FoodRequest.class);
                        if (req != null && Constants.REQ_STATUS_PENDING.equals(req.getStatus())) {
                            Map<String, Object> reqUpdates = new HashMap<>();
                            reqUpdates.put("status", Constants.REQ_STATUS_EXPIRED);
                            reqUpdates.put("donorResponse", "Donation expired before request approval.");
                            reqUpdates.put("respondedAt", now);
                            reqUpdates.put("updatedAt", now);
                            reqDoc.getReference().update(reqUpdates);

                            if (req.getRequesterId() != null && !req.getRequesterId().isEmpty()) {
                                notificationRepository.saveInAppNotification(
                                        req.getRequesterId(),
                                        "Food Already Expired",
                                        "Your pending request for \"" + d.getTitle() + "\" from " + donorName
                                                + " has expired and is no longer available.",
                                        Constants.NOTIF_TYPE_FOOD_EXPIRED,
                                        d.getId(),
                                        reqDoc.getId(),
                                        ExpiryClassifier.buildDeterministicEventKey("exp_req", d.getId(), reqDoc.getId()),
                                        Constants.NOTIF_PRIORITY_NORMAL
                                );
                            }
                        }
                    }
                });
    }

    /**
     * Checks whether a candidate community user is eligible to receive urgent/expiry alerts for a donation.
     */
    public static boolean isUserEligibleForDonationAlert(@NonNull User u, @NonNull Donation d) {
        if (u.isBlocked()) {
            return false;
        }
        String role = u.getRole();
        boolean eligibleRole = (Constants.ROLE_NGO.equals(role) && u.isApproved())
                || Constants.ROLE_RECEIVER.equals(role);
        if (!eligibleRole) {
            return false;
        }
        if (u.getUid() != null && u.getUid().equals(d.getDonorId())) {
            return false;
        }
        String userCity = u.getCity() != null ? u.getCity().trim().toLowerCase(Locale.getDefault()) : "";
        String donCity = d.getCity() != null ? d.getCity().trim().toLowerCase(Locale.getDefault()) : "";
        if (!userCity.isEmpty() && !donCity.isEmpty()) {
            if (userCity.equals(donCity)) {
                return true;
            }
            if ((u.getLatitude() == 0.0 && u.getLongitude() == 0.0)
                    || (d.getLatitude() == 0.0 && d.getLongitude() == 0.0)) {
                return false;
            }
        }
        if ((u.getLatitude() != 0.0 || u.getLongitude() != 0.0)
                && (d.getLatitude() != 0.0 || d.getLongitude() != 0.0)) {
            double distKm = MapUtil.calculateDistanceKm(
                    u.getLatitude(), u.getLongitude(), d.getLatitude(), d.getLongitude());
            return distKm < 0 || distKm <= NOTIFY_RADIUS_KM;
        }
        return true;
    }

    private void dispatchTierNotifications(@NonNull Donation d,
                                           @NonNull String eventTag,
                                           @NonNull String collectorTitle,
                                           @NonNull String collectorBody,
                                           @NonNull String type,
                                           @NonNull String priority,
                                           @NonNull String donorTitle,
                                           @NonNull String donorBody) {
        if (d.getDonorId() != null && !d.getDonorId().isEmpty()) {
            notificationRepository.saveInAppNotification(
                    d.getDonorId(),
                    donorTitle,
                    donorBody,
                    type,
                    d.getId(),
                    "",
                    ExpiryClassifier.buildDeterministicEventKey("donor_" + eventTag, d.getId(), d.getDonorId()),
                    priority
            );
        }

        firestore.collection(Constants.COLLECTION_USERS)
                .whereEqualTo("isBlocked", false)
                .limit(300)
                .get()
                .addOnSuccessListener(snaps -> {
                    List<String> recipients = new ArrayList<>();
                    for (DocumentSnapshot doc : snaps.getDocuments()) {
                        User u = doc.toObject(User.class);
                        if (u == null) {
                            continue;
                        }
                        u.setUid(doc.getId());
                        if (isUserEligibleForDonationAlert(u, d)) {
                            recipients.add(doc.getId());
                        }
                    }
                    if (!recipients.isEmpty()) {
                        notificationRepository.saveBatchNotifications(
                                recipients,
                                collectorTitle,
                                collectorBody,
                                type,
                                d.getId(),
                                eventTag + "_" + d.getId(),
                                priority
                        );
                    }
                });
    }
}
