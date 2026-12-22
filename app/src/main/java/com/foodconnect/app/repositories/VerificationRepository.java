package com.foodconnect.app.repositories;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.foodconnect.app.models.User;
import com.foodconnect.app.models.VerificationRequest;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.ImageFileUtil;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Repository for submitting and observing verification badge requests in `verificationRequests`.
 */
public class VerificationRepository {

    private final FirebaseFirestore firestore;

    public VerificationRepository() {
        this.firestore = FirebaseFirestore.getInstance();
    }

    public LiveData<Resource<String>> submitVerificationRequest(@NonNull User user,
                                                                @NonNull String requestedBadge,
                                                                @NonNull String notes,
                                                                Uri supportingDocUri) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        if (user.getUid() == null || user.getUid().isEmpty()) {
            result.setValue(Resource.error("User profile is missing."));
            return result;
        }

        if (supportingDocUri != null) {
            ImageFileUtil.encodeUriToDataUriAsync(supportingDocUri, new ImageFileUtil.ImageEncodeCallback() {
                @Override
                public void onEncoded(String dataUri) {
                    writeRequestToFirestore(user, requestedBadge, notes, dataUri, result);
                }

                @Override
                public void onError(String message) {
                    result.setValue(Resource.error("Document image encoding failed: " + message));
                }
            });
        } else {
            writeRequestToFirestore(user, requestedBadge, notes, "", result);
        }

        return result;
    }

    private void writeRequestToFirestore(@NonNull User user,
                                         @NonNull String requestedBadge,
                                         @NonNull String notes,
                                         @NonNull String docUrl,
                                         @NonNull MutableLiveData<Resource<String>> result) {
        DocumentReference reqRef = firestore
                .collection(Constants.COLLECTION_VERIFICATION_REQUESTS)
                .document();

        VerificationRequest request = new VerificationRequest();
        request.setId(reqRef.getId());
        request.setUserId(user.getUid());
        request.setUserName(user.getName() != null ? user.getName() : "");
        request.setUserRole(user.getRole() != null ? user.getRole() : "");
        request.setDonorType(user.getDonorType() != null ? user.getDonorType() : "");
        request.setBusinessOrOrgName(user.getDisplayIdentity());
        request.setRequestedBadge(requestedBadge);
        request.setRegNo(user.getRegNo() != null ? user.getRegNo() : "");
        request.setDocumentUrl(docUrl);
        request.setNotes(notes);
        request.setStatus(Constants.VERIFICATION_PENDING);
        request.setRejectionReason("");
        request.setReviewedBy("");
        request.setCreatedAt(Timestamp.now());

        reqRef.set(request)
                .addOnSuccessListener(unused -> {
                    // Mark user's own verificationStatus as PENDING (rules block user setting APPROVED)
                    firestore.collection(Constants.COLLECTION_USERS)
                            .document(user.getUid())
                            .update("verificationStatus", Constants.VERIFICATION_PENDING)
                            .addOnSuccessListener(u -> result.setValue(Resource.success(reqRef.getId())))
                            .addOnFailureListener(e -> result.setValue(Resource.success(reqRef.getId())));
                })
                .addOnFailureListener(e -> result.setValue(Resource.error(
                        e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Could not submit request.")));
    }

    public ListenerRegistration observeMyRequests(@NonNull String userId,
                                                  @NonNull MutableLiveData<Resource<List<VerificationRequest>>> liveData) {
        liveData.setValue(Resource.loading());
        return firestore.collection(Constants.COLLECTION_VERIFICATION_REQUESTS)
                .whereEqualTo("userId", userId)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        liveData.setValue(Resource.error(
                                error.getLocalizedMessage() != null ? error.getLocalizedMessage() : "Failed to load verification requests."));
                        return;
                    }
                    List<VerificationRequest> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            VerificationRequest vr = doc.toObject(VerificationRequest.class);
                            if (vr != null) {
                                vr.setId(doc.getId());
                                list.add(vr);
                            }
                        }
                    }
                    Collections.sort(list, (a, b) -> {
                        if (a.getCreatedAt() == null && b.getCreatedAt() == null) return 0;
                        if (a.getCreatedAt() == null) return 1;
                        if (b.getCreatedAt() == null) return -1;
                        return b.getCreatedAt().compareTo(a.getCreatedAt());
                    });
                    liveData.setValue(Resource.success(list));
                });
    }

    /**
     * Suggests the appropriate verification badge for a user based on role and donorType.
     */
    public static String resolveSuggestedBadge(@NonNull User user) {
        if (Constants.ROLE_NGO.equals(user.getRole())) {
            return Constants.BADGE_VERIFIED_NGO;
        }
        if (Constants.ROLE_DONOR.equals(user.getRole()) && user.isBusinessDonor()) {
            String bizType = user.getBusinessType() != null ? user.getBusinessType() : "";
            if ("Hotel".equalsIgnoreCase(bizType)) {
                return Constants.BADGE_VERIFIED_HOTEL;
            } else if ("Restaurant".equalsIgnoreCase(bizType) || "Cafe".equalsIgnoreCase(bizType)) {
                return Constants.BADGE_VERIFIED_RESTAURANT;
            }
            return Constants.BADGE_TRUSTED_PARTNER;
        }
        return Constants.BADGE_VERIFIED_INDIVIDUAL;
    }
}
