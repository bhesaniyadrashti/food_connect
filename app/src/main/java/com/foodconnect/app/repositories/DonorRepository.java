package com.foodconnect.app.repositories;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.ExpiryClassifier;
import com.foodconnect.app.utils.ImageFileUtil;
import com.foodconnect.app.utils.MapUtil;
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
 * Repository for Donor operations: creating, editing, deleting, observing donations
 * without composite-index failure, auto-expiring overdue donations, and notifying nearby collectors.
 */
public class DonorRepository {

    private static final double NEARBY_NOTIFY_RADIUS_KM = 25.0;

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;
    private final NotificationRepository notificationRepository;
    private final UrgentExpiryCoordinator urgentExpiryCoordinator;

    public DonorRepository() {
        this.firebaseAuth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
        this.notificationRepository = new NotificationRepository();
        this.urgentExpiryCoordinator = new UrgentExpiryCoordinator();
    }

    /**
     * Attaches a real-time listener for all donations created by the current donor.
     * Uses single-field query + in-memory sort so no composite index is required,
     * and automatically marks overdue non-terminal donations as Expired.
     */
    public ListenerRegistration observeMyDonations(MutableLiveData<Resource<List<Donation>>> targetLiveData) {
        targetLiveData.setValue(Resource.loading());

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            targetLiveData.setValue(Resource.error("User session expired."));
            return null;
        }

        return firestore.collection(Constants.COLLECTION_DONATIONS)
                .whereEqualTo("donorId", currentUser.getUid())
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        targetLiveData.setValue(Resource.error(getFriendlyError(error)));
                        return;
                    }
                    List<Donation> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            Donation d = doc.toObject(Donation.class);
                            if (d != null) {
                                d.setId(doc.getId());
                                if (shouldAutoExpire(d)) {
                                    d.setStatus(Constants.STATUS_EXPIRED);
                                    urgentExpiryCoordinator.expireDonationAndPendingRequests(d);
                                } else {
                                    urgentExpiryCoordinator.evaluateAndDispatch(d);
                                }
                                list.add(d);
                            }
                        }
                    }
                    Collections.sort(list, (a, b) -> {
                        long ta = a.getCreatedAt() != null ? a.getCreatedAt().toDate().getTime() : 0L;
                        long tb = b.getCreatedAt() != null ? b.getCreatedAt().toDate().getTime() : 0L;
                        return Long.compare(tb, ta);
                    });
                    targetLiveData.setValue(Resource.success(list));
                });
    }

    private boolean shouldAutoExpire(Donation d) {
        String st = d.getStatus();
        if (Constants.STATUS_COMPLETED.equals(st)
                || Constants.STATUS_CANCELLED.equals(st)
                || Constants.STATUS_EXPIRED.equals(st)) {
            return false;
        }
        return DateUtil.isExpired(d.getExpiryTime());
    }

    public LiveData<Resource<Donation>> getDonationById(@NonNull String donationId) {
        MutableLiveData<Resource<Donation>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        firestore.collection(Constants.COLLECTION_DONATIONS)
                .document(donationId)
                .get()
                .addOnSuccessListener(doc -> {
                    Donation donation = doc.toObject(Donation.class);
                    if (donation == null) {
                        result.setValue(Resource.error("Donation not found."));
                        return;
                    }
                    donation.setId(doc.getId());
                    if (shouldAutoExpire(donation)) {
                        donation.setStatus(Constants.STATUS_EXPIRED);
                        urgentExpiryCoordinator.expireDonationAndPendingRequests(donation);
                    } else {
                        urgentExpiryCoordinator.evaluateAndDispatch(donation);
                    }
                    result.setValue(Resource.success(donation));
                })
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public LiveData<Resource<User>> getNgoDetails(@NonNull String ngoUid) {
        MutableLiveData<Resource<User>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        firestore.collection(Constants.COLLECTION_USERS)
                .document(ngoUid)
                .get()
                .addOnSuccessListener(doc -> {
                    User ngo = doc.toObject(User.class);
                    if (ngo == null) {
                        result.setValue(Resource.error("Collector details unavailable."));
                        return;
                    }
                    ngo.setUid(doc.getId());
                    result.setValue(Resource.success(ngo));
                })
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    /**
     * Creates a new donation in Cloud Firestore, stamping donor business/individual identity,
     * partial-quantity tracking fields, optional Base64 image, and nearby collector notifications.
     */
    public LiveData<Resource<String>> createDonation(@NonNull Donation donation, @Nullable Uri imageUri) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            result.setValue(Resource.error("User session expired."));
            return result;
        }

        String uid = currentUser.getUid();
        firestore.collection(Constants.COLLECTION_USERS)
                .document(uid)
                .get()
                .addOnSuccessListener(userSnap -> {
                    User donor = userSnap.toObject(User.class);
                    String donorDisplayName = donor != null ? donor.getDisplayIdentity() : "Donor";
                    String donorType = donor != null && donor.getDonorType() != null
                            ? donor.getDonorType() : Constants.DONOR_TYPE_INDIVIDUAL;
                    String donorBadge = donor != null && donor.getVerificationBadge() != null
                            ? donor.getVerificationBadge() : "";
                    double donorRating = donor != null ? donor.getAverageRating() : 0.0;

                    DocumentReference newDoc = firestore.collection(Constants.COLLECTION_DONATIONS).document();
                    String donationId = newDoc.getId();
                    int totalQty = Math.max(1, donation.getTotalQuantity() > 0
                            ? donation.getTotalQuantity() : donation.getQuantity());

                    donation.setId(donationId);
                    donation.setDonorId(uid);
                    donation.setDonorDisplayName(donorDisplayName);
                    donation.setDonorType(donorType);
                    donation.setDonorVerifiedBadge(donorBadge);
                    donation.setDonorAverageRating(donorRating);

                    donation.setQuantity(totalQty);
                    donation.setTotalQuantity(totalQty);
                    donation.setReservedQuantity(0);
                    donation.setAvailableQuantity(totalQty);
                    donation.setRequestCount(0);
                    donation.setPendingRequestCount(0);
                    donation.setStatus(Constants.STATUS_AVAILABLE);
                    donation.setAcceptedBy("");
                    donation.setNgoRating(0f);
                    donation.setNgoReview("");
                    Timestamp now = Timestamp.now();
                    donation.setCreatedAt(now);
                    donation.setUpdatedAt(now);
                    String initialTier = ExpiryClassifier.classify(donation, System.currentTimeMillis());
                    boolean isUrgent = ExpiryClassifier.TIER_CRITICAL.equals(initialTier)
                            || ExpiryClassifier.TIER_URGENT.equals(initialTier);
                    boolean isExpSoon = ExpiryClassifier.TIER_EXPIRING_SOON.equals(initialTier);
                    donation.setCriticalAlertSent(ExpiryClassifier.TIER_CRITICAL.equals(initialTier));
                    donation.setUrgentAlertSent(isUrgent);
                    donation.setExpiringSoonAlertSent(isUrgent || isExpSoon);
                    donation.setExpiredAlertSent(false);

                    if (imageUri == null) {
                        donation.setImageUrl("");
                        persistNewDonation(newDoc, donation, uid, isUrgent, result);
                    } else {
                        ImageFileUtil.encodeUriToDataUriAsync(imageUri, new ImageFileUtil.ImageEncodeCallback() {
                            @Override
                            public void onEncoded(String dataUri) {
                                donation.setImageUrl(dataUri);
                                persistNewDonation(newDoc, donation, uid, isUrgent, result);
                            }

                            @Override
                            public void onError(String message) {
                                result.setValue(Resource.error("Image processing failed: " + message));
                            }
                        });
                    }
                })
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    private void persistNewDonation(DocumentReference newDoc,
                                    Donation donation,
                                    String donorUid,
                                    boolean isUrgent,
                                    MutableLiveData<Resource<String>> result) {
        newDoc.set(donation)
                .addOnSuccessListener(unused -> {
                    firestore.collection(Constants.COLLECTION_USERS)
                            .document(donorUid)
                            .update(
                                    "totalDonations", FieldValue.increment(1),
                                    "totalQuantityDonated", FieldValue.increment(donation.getTotalQuantity()),
                                    "latitude", donation.getLatitude(),
                                    "longitude", donation.getLongitude()
                            );
                    notifyNearbyCollectors(donation, isUrgent);
                    result.setValue(Resource.success(donation.getId()));
                })
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));
    }

    private void notifyNearbyCollectors(Donation donation, boolean isUrgent) {
        String tier = ExpiryClassifier.classify(donation, System.currentTimeMillis());
        if (ExpiryClassifier.TIER_CRITICAL.equals(tier)
                || ExpiryClassifier.TIER_URGENT.equals(tier)
                || ExpiryClassifier.TIER_EXPIRING_SOON.equals(tier)) {
            // Reset flag just before dispatch when newly created so initial tier alerts always fire cleanly
            donation.setCriticalAlertSent(false);
            donation.setUrgentAlertSent(false);
            donation.setExpiringSoonAlertSent(false);
            urgentExpiryCoordinator.evaluateAndDispatch(donation);
            return;
        }
        firestore.collection(Constants.COLLECTION_USERS)
                .get()
                .addOnSuccessListener(snapshots -> {
                    List<String> recipientIds = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshots.getDocuments()) {
                        User u = doc.toObject(User.class);
                        if (u == null) {
                            continue;
                        }
                        u.setUid(doc.getId());
                        if (UrgentExpiryCoordinator.isUserEligibleForDonationAlert(u, donation)) {
                            recipientIds.add(doc.getId());
                        }
                    }

                    if (!recipientIds.isEmpty()) {
                        notificationRepository.saveBatchNotifications(
                                recipientIds,
                                "New Food Donation Available",
                                donation.getDonorDisplayName()
                                        + " posted " + donation.getTotalQuantity() + " "
                                        + donation.getEffectiveUnit() + " of " + donation.getTitle()
                                        + " near " + donation.getAddress(),
                                Constants.NOTIF_TYPE_NEW_DONATION,
                                donation.getId(),
                                "new_don_" + donation.getId(),
                                Constants.NOTIF_PRIORITY_NORMAL
                        );
                    }
                });
    }

    /**
     * Updates an existing donation while no quantities have been reserved yet.
     */
    public LiveData<Resource<String>> updateDonation(@NonNull Donation donation, @Nullable Uri newImageUri) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        if (donation.getId() == null || donation.getId().isEmpty()) {
            result.setValue(Resource.error("Invalid donation ID."));
            return result;
        }

        if (newImageUri != null) {
            ImageFileUtil.encodeUriToDataUriAsync(newImageUri, new ImageFileUtil.ImageEncodeCallback() {
                @Override
                public void onEncoded(String dataUri) {
                    donation.setImageUrl(dataUri);
                    performDonationUpdate(donation, result);
                }

                @Override
                public void onError(String message) {
                    result.setValue(Resource.error("Image processing failed: " + message));
                }
            });
        } else {
            performDonationUpdate(donation, result);
        }

        return result;
    }

    private void performDonationUpdate(Donation donation, MutableLiveData<Resource<String>> result) {
        DocumentReference docRef = firestore.collection(Constants.COLLECTION_DONATIONS)
                .document(donation.getId());

        firestore.runTransaction(transaction -> {
            DocumentSnapshot snap = transaction.get(docRef);
            Donation existing = snap.toObject(Donation.class);
            if (existing == null) {
                throw new IllegalStateException("Donation not found.");
            }
            if (existing.getEffectiveReservedQuantity() > 0) {
                throw new IllegalStateException("Cannot edit a donation after quantities have been reserved.");
            }
            int newTotal = Math.max(1, donation.getTotalQuantity() > 0
                    ? donation.getTotalQuantity() : donation.getQuantity());
            Map<String, Object> updates = new HashMap<>();
            updates.put("title", donation.getTitle());
            updates.put("description", donation.getDescription());
            updates.put("foodType", donation.getFoodType());
            updates.put("foodCategory", donation.getEffectiveCategory());
            updates.put("quantity", newTotal);
            updates.put("totalQuantity", newTotal);
            updates.put("availableQuantity", newTotal);
            updates.put("unit", donation.getEffectiveUnit());
            updates.put("packedTime", donation.getPackedTime());
            updates.put("expiryTime", donation.getExpiryTime());
            updates.put("pickupDeadline", donation.getPickupDeadline());
            updates.put("isUrgent", donation.isUrgent());
            updates.put("address", donation.getAddress());
            updates.put("city", donation.getCity() != null ? donation.getCity() : "");
            updates.put("latitude", donation.getLatitude());
            updates.put("longitude", donation.getLongitude());
            updates.put("imageUrl", donation.getImageUrl() != null ? donation.getImageUrl() : "");
            updates.put("updatedAt", Timestamp.now());
            transaction.update(docRef, updates);
            return null;
        }).addOnSuccessListener(unused -> result.setValue(Resource.success(donation.getId())))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));
    }

    /**
     * Deletes an unreserved donation safely via Firestore transaction.
     */
    public LiveData<Resource<String>> deleteDonation(@NonNull String donationId) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        DocumentReference docRef = firestore.collection(Constants.COLLECTION_DONATIONS).document(donationId);
        firestore.runTransaction(transaction -> {
            DocumentSnapshot snap = transaction.get(docRef);
            Donation existing = snap.toObject(Donation.class);
            if (existing == null) {
                throw new IllegalStateException("Donation not found.");
            }
            if (existing.getEffectiveReservedQuantity() > 0) {
                throw new IllegalStateException("Cannot delete donation with reserved quantities.");
            }
            transaction.delete(docRef);
            return null;
        }).addOnSuccessListener(unused -> result.setValue(Resource.success("DELETED")))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    /**
     * Cancels a donation that has not been completed yet.
     */
    public LiveData<Resource<String>> cancelDonation(@NonNull String donationId) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        DocumentReference docRef = firestore.collection(Constants.COLLECTION_DONATIONS).document(donationId);
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", Constants.STATUS_CANCELLED);
        updates.put("availableQuantity", 0);
        updates.put("updatedAt", Timestamp.now());

        docRef.update(updates)
                .addOnSuccessListener(unused -> result.setValue(Resource.success("CANCELLED")))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));
        return result;
    }

    public LiveData<Resource<String>> rateNgo(@NonNull String donationId, float rating, @NonNull String review) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        Map<String, Object> updates = new HashMap<>();
        updates.put("ngoRating", rating);
        updates.put("ngoReview", review);

        firestore.collection(Constants.COLLECTION_DONATIONS)
                .document(donationId)
                .update(updates)
                .addOnSuccessListener(unused -> result.setValue(Resource.success("RATED")))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    private String getFriendlyError(Exception e) {
        if (e != null && e.getMessage() != null && !e.getMessage().isEmpty()) {
            return e.getMessage();
        }
        return "An unexpected error occurred.";
    }
}
