package com.foodconnect.app.repositories;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.ExpiryClassifier;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repository for NGO and Receiver operations: observing all eligible available & partially
 * reserved donations without composite index errors, syncing location, and observing community map users.
 */
public class NgoRepository {

    public static final String ERR_ALREADY_ACCEPTED = "ERR_ALREADY_ACCEPTED";
    public static final String ERR_DONATION_EXPIRED = "ERR_DONATION_EXPIRED";

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;
    private final UrgentExpiryCoordinator urgentExpiryCoordinator;

    public NgoRepository() {
        this.firebaseAuth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
        this.urgentExpiryCoordinator = new UrgentExpiryCoordinator();
    }

    /**
     * Observes donations for collector discovery (includes active eligible items plus Expired items
     * so explicit "Expired Food (History)" filter works cleanly while active queries exclude expired stock).
     */
    public ListenerRegistration observeAvailableDonations(MutableLiveData<Resource<List<Donation>>> targetLiveData) {
        targetLiveData.setValue(Resource.loading());

        return firestore.collection(Constants.COLLECTION_DONATIONS)
                .limit(300)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        targetLiveData.setValue(Resource.error(getFriendlyError(error)));
                        return;
                    }
                    List<Donation> discoveryPool = new ArrayList<>();
                    long nowMs = System.currentTimeMillis();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            Donation d = doc.toObject(Donation.class);
                            if (d == null) {
                                continue;
                            }
                            d.setId(doc.getId());
                            String st = d.getStatus();
                            if (Constants.STATUS_COMPLETED.equals(st)
                                    || Constants.STATUS_CANCELLED.equals(st)) {
                                continue;
                            }
                            if (ExpiryClassifier.isExpiredAt(d, nowMs)) {
                                if (!Constants.STATUS_EXPIRED.equals(st) || !d.isExpiredAlertSent()) {
                                    d.setStatus(Constants.STATUS_EXPIRED);
                                    urgentExpiryCoordinator.expireDonationAndPendingRequests(d);
                                }
                                discoveryPool.add(d);
                                continue;
                            }
                            if (!Constants.STATUS_FULLY_RESERVED.equals(st)
                                    && d.getEffectiveAvailableQuantity() > 0) {
                                urgentExpiryCoordinator.evaluateAndDispatch(d);
                                discoveryPool.add(d);
                            }
                        }
                    }
                    Collections.sort(discoveryPool, (a, b) -> {
                        long ea = a.getExpiryTime() != null ? a.getExpiryTime().toDate().getTime() : Long.MAX_VALUE;
                        long eb = b.getExpiryTime() != null ? b.getExpiryTime().toDate().getTime() : Long.MAX_VALUE;
                        return Long.compare(ea, eb);
                    });
                    targetLiveData.setValue(Resource.success(discoveryPool));
                });
    }

    /**
     * Observes active Donors, NGOs, and Receivers with valid coordinates for community map markers.
     */
    public ListenerRegistration observeCommunityUsers(MutableLiveData<List<User>> targetLiveData) {
        return firestore.collection(Constants.COLLECTION_USERS)
                .limit(200)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null || snapshots == null) {
                        return;
                    }
                    List<User> list = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshots.getDocuments()) {
                        User u = doc.toObject(User.class);
                        if (u != null && !u.isBlocked()
                                && (u.getLatitude() != 0.0 || u.getLongitude() != 0.0)) {
                            u.setUid(doc.getId());
                            list.add(u);
                        }
                    }
                    targetLiveData.setValue(list);
                });
    }

    public ListenerRegistration observeMyPickups(MutableLiveData<Resource<List<Donation>>> targetLiveData) {
        targetLiveData.setValue(Resource.loading());

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            targetLiveData.setValue(Resource.error("User session expired."));
            return null;
        }

        return firestore.collection(Constants.COLLECTION_DONATIONS)
                .whereEqualTo("acceptedBy", currentUser.getUid())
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

    public LiveData<Resource<Donation>> getDonationById(@NonNull String donationId) {
        MutableLiveData<Resource<Donation>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        firestore.collection(Constants.COLLECTION_DONATIONS)
                .document(donationId)
                .get()
                .addOnSuccessListener(doc -> {
                    Donation d = doc.toObject(Donation.class);
                    if (d == null) {
                        result.setValue(Resource.error("Donation not found."));
                        return;
                    }
                    d.setId(doc.getId());
                    if (!Constants.STATUS_COMPLETED.equals(d.getStatus())
                            && !Constants.STATUS_CANCELLED.equals(d.getStatus())
                            && !Constants.STATUS_EXPIRED.equals(d.getStatus())
                            && DateUtil.isExpired(d.getExpiryTime())) {
                        d.setStatus(Constants.STATUS_EXPIRED);
                        urgentExpiryCoordinator.expireDonationAndPendingRequests(d);
                    }
                    result.setValue(Resource.success(d));
                })
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public LiveData<Resource<User>> getDonorDetails(@NonNull String donorUid) {
        MutableLiveData<Resource<User>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        firestore.collection(Constants.COLLECTION_USERS)
                .document(donorUid)
                .get()
                .addOnSuccessListener(doc -> {
                    User donor = doc.toObject(User.class);
                    if (donor == null) {
                        result.setValue(Resource.error("Donor details unavailable."));
                        return;
                    }
                    donor.setUid(doc.getId());
                    result.setValue(Resource.success(donor));
                })
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public LiveData<Resource<String>> updatePickupStatus(@NonNull String donationId,
                                                         @NonNull String expectedCurrentStatus,
                                                         @NonNull String newStatus) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            result.setValue(Resource.error("User session expired."));
            return result;
        }

        String ngoUid = currentUser.getUid();
        DocumentReference docRef = firestore.collection(Constants.COLLECTION_DONATIONS).document(donationId);

        firestore.runTransaction(transaction -> {
            DocumentSnapshot snap = transaction.get(docRef);
            String currentStatus = snap.getString("status");
            String acceptedBy = snap.getString("acceptedBy");
            if (!ngoUid.equals(acceptedBy)) {
                throw new IllegalStateException("You are not assigned to this donation.");
            }
            if (!expectedCurrentStatus.equals(currentStatus)) {
                throw new IllegalStateException("Donation status has already changed.");
            }
            transaction.update(docRef, "status", newStatus);
            return null;
        }).addOnSuccessListener(unused -> result.setValue(Resource.success(newStatus)))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public void updateNgoLocation(double lat, double lng) {
        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null || (lat == 0.0 && lng == 0.0)) {
            return;
        }
        Map<String, Object> updates = new HashMap<>();
        updates.put("latitude", lat);
        updates.put("longitude", lng);
        firestore.collection(Constants.COLLECTION_USERS)
                .document(currentUser.getUid())
                .update(updates);
    }

    private String getFriendlyError(Exception e) {
        if (e != null && e.getMessage() != null && !e.getMessage().isEmpty()) {
            return e.getMessage();
        }
        return "An unexpected error occurred.";
    }
}
