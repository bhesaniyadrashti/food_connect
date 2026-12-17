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
import com.foodconnect.app.utils.ImageFileUtil;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.Timestamp;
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
 * Repository for Donor operations: creating, editing, deleting, listing donations,
 * fetching accepting NGO/Receiver contact details, and rating collectors on completed donations.
 */
public class DonorRepository {

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;

    public DonorRepository() {
        this.firebaseAuth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
    }

    /**
     * Attaches a real-time listener for all donations created by the current donor.
     * Automatically marks past-due "Available" donations as "Expired".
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
                                if (Constants.STATUS_AVAILABLE.equals(d.getStatus())
                                        && DateUtil.isExpired(d.getExpiryTime())) {
                                    d.setStatus(Constants.STATUS_EXPIRED);
                                    doc.getReference().update("status", Constants.STATUS_EXPIRED);
                                }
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
                    Donation donation = doc.toObject(Donation.class);
                    if (donation == null) {
                        result.setValue(Resource.error("Donation not found."));
                        return;
                    }
                    donation.setId(doc.getId());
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
                        result.setValue(Resource.error("NGO details unavailable."));
                        return;
                    }
                    ngo.setUid(doc.getId());
                    result.setValue(Resource.success(ngo));
                })
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    /**
     * Creates a new donation in Cloud Firestore. If an optional food image URI is provided,
     * compresses and encodes it into the Firestore document; otherwise stores an empty imageUrl.
     */
    public LiveData<Resource<String>> createDonation(@NonNull Donation donation, @Nullable Uri imageUri) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            result.setValue(Resource.error("User session expired."));
            return result;
        }

        DocumentReference newDoc = firestore.collection(Constants.COLLECTION_DONATIONS).document();
        String donationId = newDoc.getId();
        donation.setId(donationId);
        donation.setDonorId(currentUser.getUid());
        donation.setStatus(Constants.STATUS_AVAILABLE);
        donation.setAcceptedBy("");
        donation.setNgoRating(0f);
        donation.setNgoReview("");
        donation.setCreatedAt(Timestamp.now());

        if (imageUri == null) {
            donation.setImageUrl("");
            newDoc.set(donation)
                    .addOnSuccessListener(unused -> result.setValue(Resource.success(donationId)))
                    .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));
            return result;
        }

        ImageFileUtil.encodeUriToDataUriAsync(imageUri, new ImageFileUtil.ImageEncodeCallback() {
            @Override
            public void onEncoded(String dataUri) {
                donation.setImageUrl(dataUri);
                newDoc.set(donation)
                        .addOnSuccessListener(unused -> result.setValue(Resource.success(donationId)))
                        .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));
            }

            @Override
            public void onError(String message) {
                result.setValue(Resource.error("Image processing failed: " + message));
            }
        });

        return result;
    }

    /**
     * Updates an existing Available donation. Re-encodes image only if newImageUri is non-null.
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
            String currentStatus = snap.getString("status");
            if (!Constants.STATUS_AVAILABLE.equals(currentStatus)) {
                throw new IllegalStateException("Only Available donations can be edited.");
            }
            Map<String, Object> updates = new HashMap<>();
            updates.put("title", donation.getTitle());
            updates.put("description", donation.getDescription());
            updates.put("foodType", donation.getFoodType());
            updates.put("quantity", donation.getQuantity());
            updates.put("packedTime", donation.getPackedTime());
            updates.put("expiryTime", donation.getExpiryTime());
            updates.put("address", donation.getAddress());
            updates.put("latitude", donation.getLatitude());
            updates.put("longitude", donation.getLongitude());
            updates.put("imageUrl", donation.getImageUrl() != null ? donation.getImageUrl() : "");
            transaction.update(docRef, updates);
            return null;
        }).addOnSuccessListener(unused -> result.setValue(Resource.success(donation.getId())))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));
    }

    /**
     * Deletes an Available donation safely via Firestore transaction.
     */
    public LiveData<Resource<String>> deleteDonation(@NonNull String donationId) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        DocumentReference docRef = firestore.collection(Constants.COLLECTION_DONATIONS).document(donationId);
        firestore.runTransaction(transaction -> {
            DocumentSnapshot snap = transaction.get(docRef);
            String currentStatus = snap.getString("status");
            if (!Constants.STATUS_AVAILABLE.equals(currentStatus)) {
                throw new IllegalStateException("Cannot delete donation once it is accepted.");
            }
            transaction.delete(docRef);
            return null;
        }).addOnSuccessListener(unused -> result.setValue(Resource.success("DELETED")))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    /**
     * Submits a rating and review for the NGO on a completed donation.
     */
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
