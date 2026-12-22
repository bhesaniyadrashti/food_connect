package com.foodconnect.app.repositories;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.ExpiryClassifier;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repository managing the full partial-quantity FoodRequest lifecycle with atomic Firestore
 * transactions to prevent overbooking and keep donation-level & request-level statuses consistent.
 */
public class FoodRequestRepository {

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;
    private final NotificationRepository notificationRepository;
    private final UrgentExpiryCoordinator urgentExpiryCoordinator;

    public FoodRequestRepository() {
        this.firebaseAuth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
        this.notificationRepository = new NotificationRepository();
        this.urgentExpiryCoordinator = new UrgentExpiryCoordinator();
    }

    public ListenerRegistration observeRequestsForDonation(@NonNull String donationId,
                                                           MutableLiveData<Resource<List<FoodRequest>>> target) {
        target.setValue(Resource.loading());
        return firestore.collection(Constants.COLLECTION_FOOD_REQUESTS)
                .whereEqualTo("donationId", donationId)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        target.setValue(Resource.error(getFriendlyError(error)));
                        return;
                    }
                    target.setValue(Resource.success(extractSortedRequests(snapshots != null ? snapshots.getDocuments() : null)));
                });
    }

    public ListenerRegistration observeMySubmittedRequests(MutableLiveData<Resource<List<FoodRequest>>> target) {
        target.setValue(Resource.loading());
        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            target.setValue(Resource.error("User session expired."));
            return null;
        }
        return firestore.collection(Constants.COLLECTION_FOOD_REQUESTS)
                .whereEqualTo("requesterId", currentUser.getUid())
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        target.setValue(Resource.error(getFriendlyError(error)));
                        return;
                    }
                    target.setValue(Resource.success(extractSortedRequests(snapshots != null ? snapshots.getDocuments() : null)));
                });
    }

    public ListenerRegistration observeIncomingRequestsForDonor(MutableLiveData<Resource<List<FoodRequest>>> target) {
        target.setValue(Resource.loading());
        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            target.setValue(Resource.error("User session expired."));
            return null;
        }
        return firestore.collection(Constants.COLLECTION_FOOD_REQUESTS)
                .whereEqualTo("donorId", currentUser.getUid())
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        target.setValue(Resource.error(getFriendlyError(error)));
                        return;
                    }
                    target.setValue(Resource.success(extractSortedRequests(snapshots != null ? snapshots.getDocuments() : null)));
                });
    }

    private List<FoodRequest> extractSortedRequests(List<DocumentSnapshot> docs) {
        List<FoodRequest> list = new ArrayList<>();
        if (docs != null) {
            for (DocumentSnapshot doc : docs) {
                FoodRequest req = doc.toObject(FoodRequest.class);
                if (req != null) {
                    req.setId(doc.getId());
                    list.add(req);
                }
            }
        }
        Collections.sort(list, (a, b) -> {
            long ta = a.getCreatedAt() != null ? a.getCreatedAt().toDate().getTime() : 0L;
            long tb = b.getCreatedAt() != null ? b.getCreatedAt().toDate().getTime() : 0L;
            return Long.compare(tb, ta);
        });
        return list;
    }

    /**
     * Submits a request for all or partial available quantity of a donation inside a transaction.
     */
    public LiveData<Resource<String>> submitFoodRequest(@NonNull String donationId,
                                                        int requestedQuantity,
                                                        @NonNull String message) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            result.setValue(Resource.error("User session expired."));
            return result;
        }
        if (requestedQuantity <= 0) {
            result.setValue(Resource.error("Requested quantity must be greater than 0."));
            return result;
        }

        String requesterUid = currentUser.getUid();
        firestore.collection(Constants.COLLECTION_FOOD_REQUESTS)
                .whereEqualTo("donationId", donationId)
                .whereEqualTo("requesterId", requesterUid)
                .get()
                .addOnSuccessListener(existingSnap -> {
                    for (DocumentSnapshot d : existingSnap.getDocuments()) {
                        String existingStatus = d.getString("status");
                        if (Constants.REQ_STATUS_PENDING.equals(existingStatus)
                                || Constants.REQ_STATUS_ACCEPTED.equals(existingStatus)
                                || Constants.REQ_STATUS_PICKUP_SCHEDULED.equals(existingStatus)
                                || Constants.REQ_STATUS_PICKED_UP.equals(existingStatus)) {
                            result.setValue(Resource.error(
                                    "You already have an active request (" + existingStatus + ") for this donation."));
                            return;
                        }
                    }
                    executeSubmitRequestTransaction(donationId, requestedQuantity, message, requesterUid, result);
                })
                .addOnFailureListener(e ->
                        executeSubmitRequestTransaction(donationId, requestedQuantity, message, requesterUid, result));

        return result;
    }

    private void executeSubmitRequestTransaction(@NonNull String donationId,
                                                 int requestedQuantity,
                                                 @NonNull String message,
                                                 @NonNull String requesterUid,
                                                 @NonNull MutableLiveData<Resource<String>> result) {
        DocumentReference userRef = firestore.collection(Constants.COLLECTION_USERS).document(requesterUid);
        DocumentReference donationRef = firestore.collection(Constants.COLLECTION_DONATIONS).document(donationId);
        DocumentReference requestRef = firestore.collection(Constants.COLLECTION_FOOD_REQUESTS).document();

        firestore.runTransaction(transaction -> {
            DocumentSnapshot userSnap = transaction.get(userRef);
            DocumentSnapshot donationSnap = transaction.get(donationRef);

            User requester = userSnap.toObject(User.class);
            Donation donation = donationSnap.toObject(Donation.class);

            if (requester == null) {
                throw new IllegalStateException("User profile not found.");
            }
            if (requester.isBlocked()) {
                throw new IllegalStateException("Your account is blocked.");
            }
            if (Constants.ROLE_NGO.equals(requester.getRole()) && !requester.isApproved()) {
                throw new IllegalStateException("Your NGO account is pending admin approval.");
            }
            if (donation == null) {
                throw new IllegalStateException("Donation no longer exists.");
            }
            if (requesterUid.equals(donation.getDonorId())) {
                throw new IllegalStateException("You cannot request your own donation.");
            }
            String st = donation.getStatus();
            if (Constants.STATUS_COMPLETED.equals(st)
                    || Constants.STATUS_CANCELLED.equals(st)
                    || Constants.STATUS_EXPIRED.equals(st)
                    || Constants.STATUS_FULLY_RESERVED.equals(st)) {
                throw new IllegalStateException("This donation is no longer available for requests.");
            }
            if (DateUtil.isExpired(donation.getExpiryTime())) {
                urgentExpiryCoordinator.expireDonationAndPendingRequests(donation);
                throw new IllegalStateException("This donation has already expired.");
            }

            int available = donation.getEffectiveAvailableQuantity();
            if (available <= 0) {
                throw new IllegalStateException("No remaining quantity is available.");
            }
            if (requestedQuantity > available) {
                throw new IllegalStateException("Requested quantity (" + requestedQuantity
                        + ") exceeds available quantity (" + available + " " + donation.getEffectiveUnit() + ").");
            }

            Timestamp now = Timestamp.now();
            String donorRoleLabel = Constants.formatRoleDisplay(Constants.ROLE_DONOR, donation.getDonorType());
            FoodRequest req = new FoodRequest();
            req.setId(requestRef.getId());
            req.setDonationId(donationId);
            req.setDonationTitle(donation.getTitle());
            req.setDonorId(donation.getDonorId());
            req.setDonorName(donation.getDonorDisplayName() != null ? donation.getDonorDisplayName() : "Donor");
            req.setDonorRole(donorRoleLabel);
            req.setRequesterId(requesterUid);
            req.setRequesterName(requester.getName());
            req.setRequesterRole(requester.getRole());
            req.setRequesterPhone(requester.getPhone());
            req.setRequestedQuantity(requestedQuantity);
            req.setAcceptedQuantity(0);
            req.setCompletedQuantity(0);
            req.setUnit(donation.getEffectiveUnit());
            req.setMessage(message);
            req.setPickupAddress(donation.getAddress());
            req.setStatus(Constants.REQ_STATUS_PENDING);
            req.setCreatedAt(now);
            req.setUpdatedAt(now);

            transaction.set(requestRef, req);

            Map<String, Object> donationUpdates = new HashMap<>();
            donationUpdates.put("requestCount", donation.getRequestCount() + 1);
            donationUpdates.put("pendingRequestCount", donation.getPendingRequestCount() + 1);
            if (Constants.STATUS_AVAILABLE.equals(st)) {
                donationUpdates.put("status", Constants.STATUS_REQUEST_RECEIVED);
            }
            donationUpdates.put("updatedAt", now);
            transaction.update(donationRef, donationUpdates);

            String tier = ExpiryClassifier.classify(donation, System.currentTimeMillis());
            boolean isUrgentTier = ExpiryClassifier.TIER_URGENT.equals(tier)
                    || ExpiryClassifier.TIER_CRITICAL.equals(tier);
            return new String[]{
                    donation.getDonorId(),
                    donation.getTitle(),
                    requester.getName(),
                    donation.getEffectiveUnit(),
                    isUrgentTier ? "1" : "0"
            };
        }).addOnSuccessListener(meta -> {
            boolean isUrgent = "1".equals(meta[4]);
            notificationRepository.saveInAppNotification(
                    meta[0],
                    isUrgent ? "Urgent Food Request Received" : "New Food Request Received",
                    meta[2] + " requested " + requestedQuantity + " " + meta[3] + " of \"" + meta[1] + "\".",
                    Constants.NOTIF_TYPE_FOOD_REQUEST,
                    donationId,
                    requestRef.getId(),
                    "food_req_" + requestRef.getId(),
                    isUrgent ? Constants.NOTIF_PRIORITY_HIGH : Constants.NOTIF_PRIORITY_NORMAL
            );
            result.setValue(Resource.success(requestRef.getId()));
        }).addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));
    }

    /**
     * Atomically approves a pending request, reserves the requested quantity on the donation,
     * prevents overbooking across concurrent approvals, and updates donation status accordingly.
     */
    public LiveData<Resource<String>> acceptFoodRequest(@NonNull String requestId) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            result.setValue(Resource.error("User session expired."));
            return result;
        }
        String donorUid = currentUser.getUid();
        DocumentReference reqRef = firestore.collection(Constants.COLLECTION_FOOD_REQUESTS).document(requestId);

        firestore.runTransaction(transaction -> {
            DocumentSnapshot reqSnap = transaction.get(reqRef);
            FoodRequest req = reqSnap.toObject(FoodRequest.class);
            if (req == null) {
                throw new IllegalStateException("Request not found.");
            }
            if (!donorUid.equals(req.getDonorId())) {
                throw new IllegalStateException("Only the donation owner can approve this request.");
            }
            if (!Constants.REQ_STATUS_PENDING.equals(req.getStatus())) {
                throw new IllegalStateException("This request has already been processed.");
            }

            DocumentReference donRef = firestore.collection(Constants.COLLECTION_DONATIONS).document(req.getDonationId());
            DocumentReference donorProfileRef = firestore.collection(Constants.COLLECTION_USERS).document(donorUid);
            DocumentSnapshot donSnap = transaction.get(donRef);
            DocumentSnapshot donorSnap = transaction.get(donorProfileRef);
            Donation donation = donSnap.toObject(Donation.class);
            User donorProfile = donorSnap.toObject(User.class);
            if (donation == null) {
                throw new IllegalStateException("Donation no longer exists.");
            }
            if (DateUtil.isExpired(donation.getExpiryTime())
                    || Constants.STATUS_EXPIRED.equals(donation.getStatus())
                    || Constants.STATUS_CANCELLED.equals(donation.getStatus())) {
                if (DateUtil.isExpired(donation.getExpiryTime())) {
                    urgentExpiryCoordinator.expireDonationAndPendingRequests(donation);
                }
                throw new IllegalStateException("Cannot accept request because the donation is expired or cancelled.");
            }

            int total = donation.getEffectiveTotalQuantity();
            int reserved = donation.getEffectiveReservedQuantity();
            int available = Math.max(0, total - reserved);
            int requested = req.getRequestedQuantity();
            if (requested > available) {
                throw new IllegalStateException("Only " + available + " " + donation.getEffectiveUnit()
                        + " remaining; cannot reserve " + requested + ".");
            }

            String acceptedByName = donorProfile != null
                    ? donorProfile.getDisplayIdentity()
                    : (donation.getDonorDisplayName() != null ? donation.getDonorDisplayName() : "Donor");
            String acceptedByRole = donorProfile != null
                    ? Constants.formatRoleDisplay(Constants.ROLE_DONOR, donorProfile.getDonorType())
                    : Constants.formatRoleDisplay(Constants.ROLE_DONOR, donation.getDonorType());

            int newReserved = reserved + requested;
            int newAvailable = Math.max(0, total - newReserved);
            int newPending = newAvailable == 0 ? 0 : Math.max(0, donation.getPendingRequestCount() - 1);
            String newDonationStatus = newAvailable == 0
                    ? Constants.STATUS_FULLY_RESERVED
                    : Constants.STATUS_PARTIALLY_RESERVED;

            Timestamp now = Timestamp.now();
            Map<String, Object> reqUpdates = new HashMap<>();
            reqUpdates.put("status", Constants.REQ_STATUS_ACCEPTED);
            reqUpdates.put("donorRole", acceptedByRole);
            reqUpdates.put("acceptedByUid", donorUid);
            reqUpdates.put("acceptedByName", acceptedByName);
            reqUpdates.put("acceptedByRole", acceptedByRole);
            reqUpdates.put("acceptedAt", now);
            reqUpdates.put("acceptedQuantity", requested);
            reqUpdates.put("donorResponse", "Accepted by " + acceptedByName + " (" + acceptedByRole + ")");
            reqUpdates.put("respondedAt", now);
            reqUpdates.put("updatedAt", now);
            transaction.update(reqRef, reqUpdates);

            Map<String, Object> donUpdates = new HashMap<>();
            donUpdates.put("totalQuantity", total);
            donUpdates.put("reservedQuantity", newReserved);
            donUpdates.put("availableQuantity", newAvailable);
            donUpdates.put("pendingRequestCount", newPending);
            donUpdates.put("acceptedBy", req.getRequesterId());
            donUpdates.put("status", newDonationStatus);
            donUpdates.put("updatedAt", now);
            transaction.update(donRef, donUpdates);

            return new String[]{
                    req.getRequesterId(),
                    req.getDonationId(),
                    donation.getTitle(),
                    String.valueOf(requested),
                    donation.getEffectiveUnit(),
                    acceptedByName,
                    acceptedByRole,
                    String.valueOf(newAvailable)
            };
        }).addOnSuccessListener(meta -> {
            notificationRepository.saveInAppNotification(
                    meta[0],
                    "Food Request Accepted!",
                    "Accepted by " + meta[5] + " (" + meta[6] + ") for "
                            + meta[3] + " " + meta[4] + " of \"" + meta[2] + "\". You can now schedule pickup.",
                    Constants.NOTIF_TYPE_REQUEST_ACCEPTED,
                    meta[1],
                    requestId,
                    "req_acc_" + requestId
            );
            if ("0".equals(meta[7])) {
                markCompetingPendingUnavailable(meta[1], requestId, meta[2], meta[4]);
            }
            result.setValue(Resource.success(Constants.REQ_STATUS_ACCEPTED));
        }).addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    /**
     * Marks all remaining Pending requests for a fully-reserved donation as Unavailable
     * and sends an explanatory notification to every affected requester.
     */
    private void markCompetingPendingUnavailable(@NonNull String donationId,
                                                 @NonNull String acceptedRequestId,
                                                 @NonNull String donationTitle,
                                                 @NonNull String unit) {
        firestore.collection(Constants.COLLECTION_FOOD_REQUESTS)
                .whereEqualTo("donationId", donationId)
                .get()
                .addOnSuccessListener(snaps -> {
                    Timestamp now = Timestamp.now();
                    for (DocumentSnapshot doc : snaps.getDocuments()) {
                        if (acceptedRequestId.equals(doc.getId())) {
                            continue;
                        }
                        FoodRequest comp = doc.toObject(FoodRequest.class);
                        if (comp != null && Constants.REQ_STATUS_PENDING.equals(comp.getStatus())) {
                            Map<String, Object> updates = new HashMap<>();
                            updates.put("status", Constants.REQ_STATUS_UNAVAILABLE);
                            updates.put("donorResponse", "Available food quantity was fully reserved by another requester.");
                            updates.put("respondedAt", now);
                            updates.put("updatedAt", now);
                            doc.getReference().update(updates);

                            notificationRepository.saveInAppNotification(
                                    comp.getRequesterId(),
                                    "Food Request Unavailable",
                                    "Your request for " + comp.getRequestedQuantity() + " " + unit
                                            + " of \"" + donationTitle + "\" could not be fulfilled because the available food quantity was reserved by another requester.",
                                    Constants.NOTIF_TYPE_REQUEST_REJECTED,
                                    donationId,
                                    doc.getId(),
                                    "req_unavail_" + doc.getId()
                            );
                        }
                    }
                });
    }

    /**
     * Rejects a pending food request and updates pending counters on the donation.
     */
    public LiveData<Resource<String>> rejectFoodRequest(@NonNull String requestId) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            result.setValue(Resource.error("User session expired."));
            return result;
        }
        String donorUid = currentUser.getUid();
        DocumentReference reqRef = firestore.collection(Constants.COLLECTION_FOOD_REQUESTS).document(requestId);

        firestore.runTransaction(transaction -> {
            DocumentSnapshot reqSnap = transaction.get(reqRef);
            FoodRequest req = reqSnap.toObject(FoodRequest.class);
            if (req == null) {
                throw new IllegalStateException("Request not found.");
            }
            if (!donorUid.equals(req.getDonorId())) {
                throw new IllegalStateException("Only the donation owner can reject this request.");
            }
            if (!Constants.REQ_STATUS_PENDING.equals(req.getStatus())) {
                throw new IllegalStateException("This request has already been processed.");
            }

            DocumentReference donRef = firestore.collection(Constants.COLLECTION_DONATIONS).document(req.getDonationId());
            DocumentSnapshot donSnap = transaction.get(donRef);
            Donation donation = donSnap.toObject(Donation.class);

            Timestamp now = Timestamp.now();
            Map<String, Object> reqUpdates = new HashMap<>();
            reqUpdates.put("status", Constants.REQ_STATUS_REJECTED);
            reqUpdates.put("updatedAt", now);
            transaction.update(reqRef, reqUpdates);

            String donTitle = req.getDonationTitle() != null ? req.getDonationTitle() : "Food Donation";
            if (donation != null) {
                donTitle = donation.getTitle();
                int newPending = Math.max(0, donation.getPendingRequestCount() - 1);
                Map<String, Object> donUpdates = new HashMap<>();
                donUpdates.put("pendingRequestCount", newPending);
                if (donation.getEffectiveReservedQuantity() == 0
                        && newPending == 0
                        && Constants.STATUS_REQUEST_RECEIVED.equals(donation.getStatus())) {
                    donUpdates.put("status", Constants.STATUS_AVAILABLE);
                }
                donUpdates.put("updatedAt", now);
                transaction.update(donRef, donUpdates);
            }

            return new String[]{req.getRequesterId(), req.getDonationId(), donTitle};
        }).addOnSuccessListener(meta -> {
            notificationRepository.saveInAppNotification(
                    meta[0],
                    "Food Request Declined",
                    "Your request for \"" + meta[2] + "\" was declined by the donor.",
                    Constants.NOTIF_TYPE_REQUEST_REJECTED,
                    meta[1],
                    requestId,
                    "req_rej_" + requestId
            );
            result.setValue(Resource.success(Constants.REQ_STATUS_REJECTED));
        }).addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    /**
     * Schedules a pickup slot on an Accepted request.
     */
    public LiveData<Resource<String>> schedulePickup(@NonNull String requestId,
                                                     @NonNull Timestamp pickupDateTime,
                                                     @NonNull String pickupSlotText) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            result.setValue(Resource.error("User session expired."));
            return result;
        }
        String uid = currentUser.getUid();
        DocumentReference reqRef = firestore.collection(Constants.COLLECTION_FOOD_REQUESTS).document(requestId);

        firestore.runTransaction(transaction -> {
            DocumentSnapshot reqSnap = transaction.get(reqRef);
            FoodRequest req = reqSnap.toObject(FoodRequest.class);
            if (req == null) {
                throw new IllegalStateException("Request not found.");
            }
            if (!uid.equals(req.getDonorId()) && !uid.equals(req.getRequesterId())) {
                throw new IllegalStateException("Not authorized to schedule pickup for this request.");
            }
            if (!Constants.REQ_STATUS_ACCEPTED.equals(req.getStatus())) {
                throw new IllegalStateException("Pickup can only be scheduled on Accepted requests.");
            }

            DocumentReference donRef = firestore.collection(Constants.COLLECTION_DONATIONS).document(req.getDonationId());
            DocumentSnapshot donSnap = transaction.get(donRef);
            Donation donation = donSnap.toObject(Donation.class);

            Timestamp now = Timestamp.now();
            Map<String, Object> reqUpdates = new HashMap<>();
            reqUpdates.put("status", Constants.REQ_STATUS_PICKUP_SCHEDULED);
            reqUpdates.put("pickupDateTime", pickupDateTime);
            reqUpdates.put("pickupSlotText", pickupSlotText);
            reqUpdates.put("updatedAt", now);
            transaction.update(reqRef, reqUpdates);

            if (donation != null && donation.getEffectiveAvailableQuantity() == 0
                    && (Constants.STATUS_ACCEPTED.equals(donation.getStatus())
                    || Constants.STATUS_FULLY_RESERVED.equals(donation.getStatus()))) {
                transaction.update(donRef, "status", Constants.STATUS_PICKUP_SCHEDULED, "updatedAt", now);
            }

            String notifyUid = uid.equals(req.getDonorId()) ? req.getRequesterId() : req.getDonorId();
            return new String[]{notifyUid, req.getDonationId(), req.getDonationTitle()};
        }).addOnSuccessListener(meta -> {
            notificationRepository.saveInAppNotification(
                    meta[0],
                    "Pickup Scheduled",
                    "Pickup scheduled for \"" + meta[2] + "\": " + pickupSlotText,
                    Constants.NOTIF_TYPE_DONATION_STATUS,
                    meta[1],
                    requestId,
                    "req_sched_" + requestId + "_" + System.currentTimeMillis()
            );
            result.setValue(Resource.success(Constants.REQ_STATUS_PICKUP_SCHEDULED));
        }).addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    /**
     * Marks an Accepted or Pickup Scheduled request as Picked Up.
     */
    public LiveData<Resource<String>> markRequestPickedUp(@NonNull String requestId) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            result.setValue(Resource.error("User session expired."));
            return result;
        }
        String uid = currentUser.getUid();
        DocumentReference reqRef = firestore.collection(Constants.COLLECTION_FOOD_REQUESTS).document(requestId);

        firestore.runTransaction(transaction -> {
            DocumentSnapshot reqSnap = transaction.get(reqRef);
            FoodRequest req = reqSnap.toObject(FoodRequest.class);
            if (req == null) {
                throw new IllegalStateException("Request not found.");
            }
            if (!uid.equals(req.getDonorId()) && !uid.equals(req.getRequesterId())) {
                throw new IllegalStateException("Not authorized.");
            }
            if (!Constants.REQ_STATUS_ACCEPTED.equals(req.getStatus())
                    && !Constants.REQ_STATUS_PICKUP_SCHEDULED.equals(req.getStatus())) {
                throw new IllegalStateException("Request must be Accepted or Pickup Scheduled first.");
            }

            DocumentReference donRef = firestore.collection(Constants.COLLECTION_DONATIONS).document(req.getDonationId());
            DocumentSnapshot donSnap = transaction.get(donRef);
            Donation donation = donSnap.toObject(Donation.class);

            Timestamp now = Timestamp.now();
            transaction.update(reqRef, "status", Constants.REQ_STATUS_PICKED_UP, "updatedAt", now);

            if (donation != null && donation.getEffectiveAvailableQuantity() == 0
                    && (Constants.STATUS_ACCEPTED.equals(donation.getStatus())
                    || Constants.STATUS_FULLY_RESERVED.equals(donation.getStatus())
                    || Constants.STATUS_PICKUP_SCHEDULED.equals(donation.getStatus()))) {
                transaction.update(donRef, "status", Constants.STATUS_PICKED_UP, "updatedAt", now);
            }

            String notifyUid = uid.equals(req.getDonorId()) ? req.getRequesterId() : req.getDonorId();
            return new String[]{notifyUid, req.getDonationId(), req.getDonationTitle()};
        }).addOnSuccessListener(meta -> {
            notificationRepository.saveInAppNotification(
                    meta[0],
                    "Food Picked Up",
                    "Order for \"" + meta[2] + "\" has been marked Picked Up.",
                    Constants.NOTIF_TYPE_DONATION_STATUS,
                    meta[1],
                    requestId,
                    "req_picked_" + requestId
            );
            result.setValue(Resource.success(Constants.REQ_STATUS_PICKED_UP));
        }).addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    /**
     * Marks a request as Handed Over by the Donor -> transitions to Awaiting Receiver Confirmation.
     */
    public LiveData<Resource<String>> markHandedOver(@NonNull String requestId) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            result.setValue(Resource.error("User session expired."));
            return result;
        }
        String uid = currentUser.getUid();
        DocumentReference reqRef = firestore.collection(Constants.COLLECTION_FOOD_REQUESTS).document(requestId);

        firestore.runTransaction(transaction -> {
            DocumentSnapshot reqSnap = transaction.get(reqRef);
            FoodRequest req = reqSnap.toObject(FoodRequest.class);
            if (req == null) {
                throw new IllegalStateException("Request not found.");
            }
            if (!uid.equals(req.getDonorId())) {
                throw new IllegalStateException("Only the donor can mark food as Handed Over.");
            }
            String st = req.getStatus();
            if (!Constants.REQ_STATUS_ACCEPTED.equals(st)
                    && !Constants.REQ_STATUS_PICKUP_SCHEDULED.equals(st)
                    && !Constants.REQ_STATUS_PICKED_UP.equals(st)) {
                throw new IllegalStateException("Request must be Accepted, Scheduled, or Picked Up first.");
            }

            DocumentReference donRef = firestore.collection(Constants.COLLECTION_DONATIONS).document(req.getDonationId());
            DocumentSnapshot donSnap = transaction.get(donRef);
            Donation donation = donSnap.toObject(Donation.class);

            Timestamp now = Timestamp.now();
            Map<String, Object> reqUpdates = new HashMap<>();
            reqUpdates.put("status", Constants.REQ_STATUS_AWAITING_CONFIRMATION);
            reqUpdates.put("donorHandedOver", true);
            reqUpdates.put("handedOverAt", now);
            reqUpdates.put("updatedAt", now);
            transaction.update(reqRef, reqUpdates);

            if (donation != null && donation.getEffectiveAvailableQuantity() == 0
                    && !Constants.STATUS_COMPLETED.equals(donation.getStatus())) {
                transaction.update(donRef, "status", Constants.STATUS_HANDED_OVER, "updatedAt", now);
            }

            return new String[]{req.getRequesterId(), req.getDonationId(), req.getDonationTitle()};
        }).addOnSuccessListener(meta -> {
            notificationRepository.saveInAppNotification(
                    meta[0],
                    "Food Handed Over — Confirm Receipt",
                    "The donor marked \"" + meta[2] + "\" as Handed Over. Please confirm receipt and actual quantity in FoodConnect.",
                    Constants.NOTIF_TYPE_DONATION_STATUS,
                    meta[1],
                    requestId,
                    "req_handover_" + requestId
            );
            result.setValue(Resource.success(Constants.REQ_STATUS_AWAITING_CONFIRMATION));
        }).addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    /**
     * Two-party completion confirmation by the Collector (NGO / Receiver) with actual quantity
     * received. Prevents duplicate completion and double counting via transaction guards.
     */
    public LiveData<Resource<String>> confirmReceipt(@NonNull String requestId, int actualReceivedQty) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            result.setValue(Resource.error("User session expired."));
            return result;
        }
        String uid = currentUser.getUid();
        DocumentReference reqRef = firestore.collection(Constants.COLLECTION_FOOD_REQUESTS).document(requestId);

        firestore.runTransaction(transaction -> {
            DocumentSnapshot reqSnap = transaction.get(reqRef);
            FoodRequest req = reqSnap.toObject(FoodRequest.class);
            if (req == null) {
                throw new IllegalStateException("Request not found.");
            }
            if (!uid.equals(req.getRequesterId())) {
                throw new IllegalStateException("Only the requesting collector can confirm receipt.");
            }
            if (Constants.REQ_STATUS_COMPLETED.equals(req.getStatus()) || req.isReceiverConfirmed()) {
                throw new IllegalStateException("Receipt has already been confirmed.");
            }
            int acceptedQty = req.getEffectiveAcceptedQuantity();
            if (acceptedQty <= 0) {
                throw new IllegalStateException("Request has not been accepted yet.");
            }
            if (actualReceivedQty < 1 || actualReceivedQty > acceptedQty) {
                throw new IllegalStateException("Actual received quantity must be between 1 and " + acceptedQty + ".");
            }

            DocumentReference donRef = firestore.collection(Constants.COLLECTION_DONATIONS).document(req.getDonationId());
            DocumentSnapshot donSnap = transaction.get(donRef);
            Donation donation = donSnap.toObject(Donation.class);

            Timestamp now = Timestamp.now();
            Map<String, Object> reqUpdates = new HashMap<>();
            reqUpdates.put("status", Constants.REQ_STATUS_COMPLETED);
            reqUpdates.put("receiverConfirmed", true);
            reqUpdates.put("completedQuantity", actualReceivedQty);
            reqUpdates.put("completedAt", now);
            reqUpdates.put("updatedAt", now);
            transaction.update(reqRef, reqUpdates);

            boolean transitionToCompleted = false;
            if (donation != null) {
                boolean wasAlreadyCompleted = Constants.STATUS_COMPLETED.equals(donation.getStatus());
                int newCompleted = donation.getCompletedQuantity() + actualReceivedQty;
                int total = donation.getEffectiveTotalQuantity();
                int reserved = donation.getEffectiveReservedQuantity();
                int diff = acceptedQty - actualReceivedQty;
                int adjustedReserved = Math.max(0, reserved - diff);
                int adjustedAvailable = Math.max(0, total - adjustedReserved);

                Map<String, Object> donUpdates = new HashMap<>();
                donUpdates.put("completedQuantity", newCompleted);
                if (diff > 0) {
                    donUpdates.put("reservedQuantity", adjustedReserved);
                    if (!DateUtil.isExpired(donation.getExpiryTime()) && !wasAlreadyCompleted) {
                        donUpdates.put("availableQuantity", adjustedAvailable);
                    }
                }
                if (!wasAlreadyCompleted && (newCompleted >= adjustedReserved && adjustedAvailable == 0
                        || newCompleted >= total)) {
                    donUpdates.put("status", Constants.STATUS_COMPLETED);
                    transitionToCompleted = true;
                }
                donUpdates.put("updatedAt", now);
                transaction.update(donRef, donUpdates);
            }

            if (transitionToCompleted) {
                DocumentReference donorRef = firestore.collection(Constants.COLLECTION_USERS).document(req.getDonorId());
                transaction.update(donorRef, "completedDonations", FieldValue.increment(1));
            }

            String tier = donation != null
                    ? ExpiryClassifier.classify(donation, System.currentTimeMillis())
                    : ExpiryClassifier.TIER_NORMAL;
            boolean wasUrgent = (donation != null && donation.isUrgent())
                    || ExpiryClassifier.TIER_URGENT.equals(tier)
                    || ExpiryClassifier.TIER_CRITICAL.equals(tier);

            return new String[]{
                    req.getDonorId(),
                    req.getDonationId(),
                    req.getDonationTitle(),
                    String.valueOf(actualReceivedQty),
                    req.getUnit() != null ? req.getUnit() : "Meals",
                    req.getRequesterName() != null ? req.getRequesterName() : "Collector",
                    wasUrgent ? "1" : "0"
            };
        }).addOnSuccessListener(meta -> {
            boolean wasUrgent = "1".equals(meta[6]);
            notificationRepository.saveInAppNotification(
                    meta[0],
                    wasUrgent ? "Urgent Donation Completed!" : "Food Receipt Confirmed & Completed",
                    meta[5] + " confirmed receiving " + meta[3] + " " + meta[4]
                            + " of \"" + meta[2] + "\". You can now submit a rating.",
                    Constants.NOTIF_TYPE_DONATION_STATUS,
                    meta[1],
                    requestId,
                    "req_comp_" + requestId
            );
            result.setValue(Resource.success(Constants.REQ_STATUS_COMPLETED));
        }).addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    /**
     * Marks a Picked Up (or Accepted/Scheduled/Handed Over) request as Completed and checks whether
     * all quantities of the parent donation are now completed. Prevents duplicate completion.
     */
    public LiveData<Resource<String>> markRequestCompleted(@NonNull String requestId) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            result.setValue(Resource.error("User session expired."));
            return result;
        }
        String uid = currentUser.getUid();
        DocumentReference reqRef = firestore.collection(Constants.COLLECTION_FOOD_REQUESTS).document(requestId);

        firestore.runTransaction(transaction -> {
            DocumentSnapshot reqSnap = transaction.get(reqRef);
            FoodRequest req = reqSnap.toObject(FoodRequest.class);
            if (req == null) {
                throw new IllegalStateException("Request not found.");
            }
            if (!uid.equals(req.getDonorId()) && !uid.equals(req.getRequesterId())) {
                throw new IllegalStateException("Not authorized.");
            }
            if (Constants.REQ_STATUS_COMPLETED.equals(req.getStatus())) {
                throw new IllegalStateException("This request is already Completed.");
            }
            if (!Constants.REQ_STATUS_PICKED_UP.equals(req.getStatus())
                    && !Constants.REQ_STATUS_PICKUP_SCHEDULED.equals(req.getStatus())
                    && !Constants.REQ_STATUS_ACCEPTED.equals(req.getStatus())
                    && !Constants.REQ_STATUS_AWAITING_CONFIRMATION.equals(req.getStatus())
                    && !Constants.REQ_STATUS_HANDED_OVER.equals(req.getStatus())) {
                throw new IllegalStateException("Cannot complete request from current status.");
            }

            DocumentReference donRef = firestore.collection(Constants.COLLECTION_DONATIONS).document(req.getDonationId());
            DocumentSnapshot donSnap = transaction.get(donRef);
            Donation donation = donSnap.toObject(Donation.class);

            int completedQty = req.getEffectiveAcceptedQuantity();
            Timestamp now = Timestamp.now();
            Map<String, Object> reqUpdates = new HashMap<>();
            reqUpdates.put("status", Constants.REQ_STATUS_COMPLETED);
            reqUpdates.put("receiverConfirmed", true);
            reqUpdates.put("completedQuantity", completedQty);
            reqUpdates.put("completedAt", now);
            reqUpdates.put("updatedAt", now);
            transaction.update(reqRef, reqUpdates);

            boolean donationFullyCompleted = false;
            if (donation != null && !Constants.STATUS_COMPLETED.equals(donation.getStatus())) {
                int newCompleted = donation.getCompletedQuantity() + completedQty;
                int total = donation.getEffectiveTotalQuantity();
                Map<String, Object> donUpdates = new HashMap<>();
                donUpdates.put("completedQuantity", newCompleted);
                if (newCompleted >= total || (donation.getEffectiveAvailableQuantity() == 0
                        && newCompleted >= donation.getEffectiveReservedQuantity())) {
                    donUpdates.put("status", Constants.STATUS_COMPLETED);
                    donationFullyCompleted = true;
                }
                donUpdates.put("updatedAt", now);
                transaction.update(donRef, donUpdates);
            }

            if (donationFullyCompleted) {
                DocumentReference donorRef = firestore.collection(Constants.COLLECTION_USERS).document(req.getDonorId());
                transaction.update(donorRef, "completedDonations", FieldValue.increment(1));
            }

            String notifyUid = uid.equals(req.getDonorId()) ? req.getRequesterId() : req.getDonorId();
            return new String[]{notifyUid, req.getDonationId(), req.getDonationTitle()};
        }).addOnSuccessListener(meta -> {
            notificationRepository.saveInAppNotification(
                    meta[0],
                    "Donation Pickup Completed",
                    "\"" + meta[2] + "\" has been marked Completed. You can now leave a rating & review!",
                    Constants.NOTIF_TYPE_DONATION_STATUS,
                    meta[1],
                    requestId,
                    "req_comp_" + requestId
            );
            result.setValue(Resource.success(Constants.REQ_STATUS_COMPLETED));
        }).addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    /**
     * Cancels a Pending, Accepted, or Pickup Scheduled request and restores any reserved
     * quantity back to the parent donation if not expired/completed.
     */
    public LiveData<Resource<String>> cancelFoodRequest(@NonNull String requestId) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            result.setValue(Resource.error("User session expired."));
            return result;
        }
        String uid = currentUser.getUid();
        DocumentReference reqRef = firestore.collection(Constants.COLLECTION_FOOD_REQUESTS).document(requestId);

        firestore.runTransaction(transaction -> {
            DocumentSnapshot reqSnap = transaction.get(reqRef);
            FoodRequest req = reqSnap.toObject(FoodRequest.class);
            if (req == null) {
                throw new IllegalStateException("Request not found.");
            }
            if (!uid.equals(req.getDonorId()) && !uid.equals(req.getRequesterId())) {
                throw new IllegalStateException("Not authorized to cancel this request.");
            }
            String st = req.getStatus();
            if (!Constants.REQ_STATUS_PENDING.equals(st)
                    && !Constants.REQ_STATUS_ACCEPTED.equals(st)
                    && !Constants.REQ_STATUS_PICKUP_SCHEDULED.equals(st)) {
                throw new IllegalStateException("Only Pending, Accepted, or Scheduled requests can be cancelled.");
            }

            DocumentReference donRef = firestore.collection(Constants.COLLECTION_DONATIONS).document(req.getDonationId());
            DocumentSnapshot donSnap = transaction.get(donRef);
            Donation donation = donSnap.toObject(Donation.class);

            Timestamp now = Timestamp.now();
            transaction.update(reqRef, "status", Constants.REQ_STATUS_CANCELLED, "updatedAt", now);

            if (donation != null) {
                int total = donation.getEffectiveTotalQuantity();
                int reserved = donation.getEffectiveReservedQuantity();
                int available = donation.getEffectiveAvailableQuantity();
                int pending = donation.getPendingRequestCount();

                Map<String, Object> donUpdates = new HashMap<>();
                if (Constants.REQ_STATUS_PENDING.equals(st)) {
                    pending = Math.max(0, pending - 1);
                    donUpdates.put("pendingRequestCount", pending);
                } else {
                    reserved = Math.max(0, reserved - req.getRequestedQuantity());
                    available = Math.min(total, available + req.getRequestedQuantity());
                    donUpdates.put("reservedQuantity", reserved);
                    donUpdates.put("availableQuantity", available);
                }

                String donStatus = donation.getStatus();
                if (!Constants.STATUS_COMPLETED.equals(donStatus)
                        && !Constants.STATUS_CANCELLED.equals(donStatus)
                        && !Constants.STATUS_EXPIRED.equals(donStatus)) {
                    if (DateUtil.isExpired(donation.getExpiryTime())) {
                        donUpdates.put("status", Constants.STATUS_EXPIRED);
                    } else if (reserved > 0) {
                        donUpdates.put("status", Constants.STATUS_PARTIALLY_RESERVED);
                    } else if (pending > 0) {
                        donUpdates.put("status", Constants.STATUS_REQUEST_RECEIVED);
                    } else {
                        donUpdates.put("status", Constants.STATUS_AVAILABLE);
                    }
                }
                donUpdates.put("updatedAt", now);
                transaction.update(donRef, donUpdates);
            }

            String notifyUid = uid.equals(req.getDonorId()) ? req.getRequesterId() : req.getDonorId();
            return new String[]{notifyUid, req.getDonationId(), req.getDonationTitle()};
        }).addOnSuccessListener(meta -> {
            notificationRepository.saveInAppNotification(
                    meta[0],
                    "Food Request Cancelled",
                    "A request for \"" + meta[2] + "\" was cancelled.",
                    Constants.NOTIF_TYPE_DONATION_STATUS,
                    meta[1],
                    requestId,
                    "req_can_" + requestId
            );
            result.setValue(Resource.success(Constants.REQ_STATUS_CANCELLED));
        }).addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    private String getFriendlyError(Exception e) {
        if (e != null && e.getMessage() != null && !e.getMessage().isEmpty()) {
            return e.getMessage();
        }
        return "An unexpected error occurred.";
    }
}
