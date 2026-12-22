package com.foodconnect.app.demo;

import androidx.annotation.NonNull;

import com.foodconnect.app.models.AppNotification;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.Report;
import com.foodconnect.app.models.Review;
import com.foodconnect.app.models.User;
import com.foodconnect.app.models.VerificationRequest;
import com.foodconnect.app.utils.Constants;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Validates referential integrity, quantity math, unit consistency, review rules,
 * verification integrity, and location bounds across any dataset (in-memory or Firestore).
 */
public final class DemoIntegrityValidator {

    public static class ValidationResult {
        public final boolean valid;
        public final List<String> errors;
        public final int checkedUsers;
        public final int checkedDonations;
        public final int checkedRequests;
        public final int checkedReviews;
        public final int checkedNotifications;
        public final int checkedVerifications;

        public ValidationResult(List<String> errors,
                                int checkedUsers,
                                int checkedDonations,
                                int checkedRequests,
                                int checkedReviews,
                                int checkedNotifications,
                                int checkedVerifications) {
            this.valid = errors.isEmpty();
            this.errors = errors;
            this.checkedUsers = checkedUsers;
            this.checkedDonations = checkedDonations;
            this.checkedRequests = checkedRequests;
            this.checkedReviews = checkedReviews;
            this.checkedNotifications = checkedNotifications;
            this.checkedVerifications = checkedVerifications;
        }
    }

    private DemoIntegrityValidator() {
    }

    public static ValidationResult validate(@NonNull List<User> users,
                                            @NonNull List<Donation> donations,
                                            @NonNull List<FoodRequest> requests,
                                            @NonNull List<Review> reviews,
                                            @NonNull List<AppNotification> notifications,
                                            @NonNull List<VerificationRequest> verifications) {
        List<String> errors = new ArrayList<>();

        Set<String> userIds = new HashSet<>();
        for (User u : users) {
            if (u.getUid() == null || u.getUid().trim().isEmpty()) {
                errors.add("User with missing UID found.");
            } else {
                userIds.add(u.getUid());
            }
        }

        Map<String, Donation> donationMap = new HashMap<>();
        for (Donation d : donations) {
            if (d.getId() == null || d.getId().trim().isEmpty()) {
                errors.add("Donation with missing ID found.");
                continue;
            }
            donationMap.put(d.getId(), d);
            if (!userIds.contains(d.getDonorId())) {
                errors.add("Donation " + d.getId() + " references unknown donorId " + d.getDonorId());
            }
            if (d.getTotalQuantity() <= 0) {
                errors.add("Donation " + d.getId() + " has non-positive totalQuantity " + d.getTotalQuantity());
            }
            if (d.getReservedQuantity() < 0 || d.getAvailableQuantity() < 0) {
                errors.add("Donation " + d.getId() + " has negative quantity.");
            }
            if (d.getReservedQuantity() + d.getAvailableQuantity() != d.getTotalQuantity()) {
                errors.add("Donation " + d.getId() + " quantity mismatch: reserved("
                        + d.getReservedQuantity() + ") + available(" + d.getAvailableQuantity()
                        + ") != total(" + d.getTotalQuantity() + ")");
            }
            if (d.getLatitude() < 6.0 || d.getLatitude() > 38.0
                    || d.getLongitude() < 68.0 || d.getLongitude() > 98.0) {
                errors.add("Donation " + d.getId() + " has non-India coordinates ("
                        + d.getLatitude() + ", " + d.getLongitude() + ")");
            }
        }

        Map<String, FoodRequest> requestMap = new HashMap<>();
        Map<String, Integer> activeReservedByDonation = new HashMap<>();
        for (FoodRequest fr : requests) {
            if (fr.getId() == null || fr.getId().trim().isEmpty()) {
                errors.add("FoodRequest missing ID.");
                continue;
            }
            requestMap.put(fr.getId(), fr);
            Donation don = donationMap.get(fr.getDonationId());
            if (don == null) {
                errors.add("Request " + fr.getId() + " references missing donation " + fr.getDonationId());
            } else {
                if (fr.getUnit() != null && don.getUnit() != null && !fr.getUnit().equals(don.getUnit())) {
                    errors.add("Request " + fr.getId() + " unit mismatch (" + fr.getUnit() + " != " + don.getUnit() + ")");
                }
                if (fr.getRequesterId() != null && fr.getRequesterId().equals(don.getDonorId())) {
                    errors.add("Request " + fr.getId() + " has same requesterId and donorId.");
                }
            }
            if (!userIds.contains(fr.getRequesterId())) {
                errors.add("Request " + fr.getId() + " references missing requesterId " + fr.getRequesterId());
            }
            if (fr.getRequestedQuantity() <= 0) {
                errors.add("Request " + fr.getId() + " has non-positive requestedQuantity.");
            }
            if (fr.getAcceptedByRole() != null && !fr.getAcceptedByRole().trim().isEmpty()
                    && Constants.ROLE_NGO.equalsIgnoreCase(fr.getAcceptedByRole().trim())) {
                errors.add("Request " + fr.getId() + " has invalid acceptedByRole=NGO (must be Donor/Business Donor).");
            }
            String st = fr.getStatus();
            if (Constants.REQ_STATUS_COMPLETED.equals(st)) {
                activeReservedByDonation.put(fr.getDonationId(),
                        activeReservedByDonation.getOrDefault(fr.getDonationId(), 0) + fr.getEffectiveCompletedQuantity());
            } else if (Constants.REQ_STATUS_ACCEPTED.equals(st)
                    || Constants.REQ_STATUS_PICKUP_SCHEDULED.equals(st)
                    || Constants.REQ_STATUS_PICKED_UP.equals(st)
                    || Constants.REQ_STATUS_HANDED_OVER.equals(st)
                    || Constants.REQ_STATUS_AWAITING_CONFIRMATION.equals(st)) {
                activeReservedByDonation.put(fr.getDonationId(),
                        activeReservedByDonation.getOrDefault(fr.getDonationId(), 0) + fr.getEffectiveAcceptedQuantity());
            }
        }

        for (Donation d : donations) {
            int summed = activeReservedByDonation.getOrDefault(d.getId(), 0);
            if (summed != d.getReservedQuantity()) {
                errors.add("Donation " + d.getId() + " active request sum (" + summed
                        + ") != reservedQuantity (" + d.getReservedQuantity() + ")");
            }
        }

        for (Review r : reviews) {
            FoodRequest fr = requestMap.get(r.getRequestId());
            if (fr == null) {
                errors.add("Review " + r.getId() + " references missing request " + r.getRequestId());
            } else if (!Constants.REQ_STATUS_COMPLETED.equals(fr.getStatus())) {
                errors.add("Review " + r.getId() + " references non-completed request " + r.getRequestId());
            }
            if (r.getReviewerId() != null && r.getReviewerId().equals(r.getTargetUserId())) {
                errors.add("Review " + r.getId() + " is a self-review.");
            }
            if (r.getRating() < 1f || r.getRating() > 5f) {
                errors.add("Review " + r.getId() + " rating out of bounds: " + r.getRating());
            }
            String expectedId = r.getRequestId() + "_" + r.getReviewerId();
            if (!expectedId.equals(r.getId())) {
                errors.add("Review " + r.getId() + " does not use duplicate-proof ID " + expectedId);
            }
        }

        for (AppNotification n : notifications) {
            if (!userIds.contains(n.getUserId())) {
                errors.add("Notification " + n.getId() + " references missing userId " + n.getUserId());
            }
        }

        for (VerificationRequest vr : verifications) {
            if (!userIds.contains(vr.getUserId())) {
                errors.add("VerificationRequest " + vr.getId() + " references missing userId " + vr.getUserId());
            }
        }

        return new ValidationResult(
                errors,
                users.size(),
                donations.size(),
                requests.size(),
                reviews.size(),
                notifications.size(),
                verifications.size()
        );
    }
}
