package com.foodconnect.app.repositories;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repository for NGO operations: observing available donations, observing accepted pickups,
 * fetching donor contact details, and atomic Firestore transactions for accepting & updating status.
 */
public class NgoRepository {

    public static final String ERR_ALREADY_ACCEPTED = "ERR_ALREADY_ACCEPTED";
    public static final String ERR_DONATION_EXPIRED = "ERR_DONATION_EXPIRED";

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;

    public NgoRepository() {
        this.firebaseAuth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
    }

    public ListenerRegistration observeAvailableDonations(MutableLiveData<Resource<List<Donation>>> targetLiveData) {
        targetLiveData.setValue(Resource.loading());

        return firestore.collection(Constants.COLLECTION_DONATIONS)
                .whereEqualTo("status", Constants.STATUS_AVAILABLE)
                .orderBy("expiryTime", Query.Direction.ASCENDING)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        targetLiveData.setValue(Resource.error(getFriendlyError(error)));
                        return;
                    }
                    List<Donation> available = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            Donation d = doc.toObject(Donation.class);
                            if (d != null && !DateUtil.isExpired(d.getExpiryTime())) {
                                d.setId(doc.getId());
                                available.add(d);
                            }
                        }
                    }
                    targetLiveData.setValue(Resource.success(available));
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
                .orderBy("createdAt", Query.Direction.DESCENDING)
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

    /**
     * Atomically accepts an Available donation inside a Firestore transaction so two NGOs
     * cannot claim the same donation simultaneously.
     */
    public LiveData<Resource<String>> acceptDonation(@NonNull String donationId) {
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
            Donation donation = snap.toObject(Donation.class);
            if (donation == null) {
                throw new IllegalStateException("Donation no longer exists.");
            }
            if (!Constants.STATUS_AVAILABLE.equals(donation.getStatus())) {
                throw new IllegalStateException(ERR_ALREADY_ACCEPTED);
            }
            if (DateUtil.isExpired(donation.getExpiryTime())) {
                throw new IllegalStateException(ERR_DONATION_EXPIRED);
            }
            Map<String, Object> updates = new HashMap<>();
            updates.put("status", Constants.STATUS_ACCEPTED);
            updates.put("acceptedBy", ngoUid);
            transaction.update(docRef, updates);
            return null;
        }).addOnSuccessListener(unused -> result.setValue(Resource.success(Constants.STATUS_ACCEPTED)))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    /**
     * Atomically advances or cancels an accepted donation's status for the owning NGO.
     */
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
