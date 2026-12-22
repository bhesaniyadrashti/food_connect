package com.foodconnect.app.repositories;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.foodconnect.app.models.BroadcastResult;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.Report;
import com.foodconnect.app.models.Review;
import com.foodconnect.app.models.User;
import com.foodconnect.app.models.VerificationRequest;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.Resource;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repository for Administrator operations: monitoring users, approving/rejecting NGOs,
 * blocking/deleting users, managing all donations, broadcasting alerts, and resolving reports.
 */
public class AdminRepository {

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;
    private final NotificationRepository notificationRepository;

    public AdminRepository() {
        this.firebaseAuth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
        this.notificationRepository = new NotificationRepository();
    }

    public ListenerRegistration observeAllUsers(MutableLiveData<Resource<List<User>>> liveData) {
        liveData.setValue(Resource.loading());
        return firestore.collection(Constants.COLLECTION_USERS)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(350)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        liveData.setValue(Resource.error(getFriendlyError(error)));
                        return;
                    }
                    List<User> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            User user = doc.toObject(User.class);
                            if (user != null) {
                                user.setUid(doc.getId());
                                list.add(user);
                            }
                        }
                    }
                    liveData.setValue(Resource.success(list));
                });
    }

    public ListenerRegistration observeAllDonations(MutableLiveData<Resource<List<Donation>>> liveData) {
        liveData.setValue(Resource.loading());
        return firestore.collection(Constants.COLLECTION_DONATIONS)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(350)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        liveData.setValue(Resource.error(getFriendlyError(error)));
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
                    liveData.setValue(Resource.success(list));
                });
    }

    public ListenerRegistration observeAllReports(MutableLiveData<Resource<List<Report>>> liveData) {
        liveData.setValue(Resource.loading());
        return firestore.collection(Constants.COLLECTION_REPORTS)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        liveData.setValue(Resource.error(getFriendlyError(error)));
                        return;
                    }
                    List<Report> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            Report report = doc.toObject(Report.class);
                            if (report != null) {
                                report.setId(doc.getId());
                                list.add(report);
                            }
                        }
                    }
                    liveData.setValue(Resource.success(list));
                });
    }

    public LiveData<Resource<String>> approveNgo(@NonNull String ngoUid) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        Map<String, Object> updates = new HashMap<>();
        updates.put("isApproved", true);
        updates.put("ngoRejected", false);
        updates.put("rejectionReason", "");
        updates.put("verificationStatus", Constants.VERIFICATION_APPROVED);
        updates.put("verificationBadge", Constants.BADGE_VERIFIED_NGO);

        firestore.collection(Constants.COLLECTION_USERS)
                .document(ngoUid)
                .update(updates)
                .addOnSuccessListener(unused -> {
                    notificationRepository.saveInAppNotification(
                            ngoUid,
                            "NGO Account Approved",
                            "Your NGO verification has been approved! You can now browse and request food donations.",
                            Constants.NOTIF_TYPE_NGO_APPROVAL,
                            "",
                            "",
                            "ngo_approve_" + ngoUid + "_" + System.currentTimeMillis()
                    );
                    result.setValue(Resource.success("APPROVED"));
                })
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public LiveData<Resource<String>> rejectNgo(@NonNull String ngoUid, @NonNull String reason) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        Map<String, Object> updates = new HashMap<>();
        updates.put("isApproved", false);
        updates.put("ngoRejected", true);
        updates.put("rejectionReason", reason);
        updates.put("verificationStatus", Constants.VERIFICATION_REJECTED);
        updates.put("verificationBadge", "");

        firestore.collection(Constants.COLLECTION_USERS)
                .document(ngoUid)
                .update(updates)
                .addOnSuccessListener(unused -> {
                    notificationRepository.saveInAppNotification(
                            ngoUid,
                            "NGO Verification Update",
                            reason,
                            Constants.NOTIF_TYPE_NGO_APPROVAL,
                            "",
                            "",
                            "ngo_reject_" + ngoUid + "_" + System.currentTimeMillis()
                    );
                    result.setValue(Resource.success("REJECTED"));
                })
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public LiveData<Resource<String>> setUserBlocked(@NonNull String uid, boolean blocked) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        firestore.collection(Constants.COLLECTION_USERS)
                .document(uid)
                .update("isBlocked", blocked)
                .addOnSuccessListener(unused -> result.setValue(Resource.success("UPDATED")))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public LiveData<Resource<String>> deleteUser(@NonNull String uid) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        firestore.collection(Constants.COLLECTION_USERS)
                .document(uid)
                .delete()
                .addOnSuccessListener(unused -> result.setValue(Resource.success("DELETED")))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public LiveData<Resource<String>> cancelDonation(@NonNull String donationId) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        firestore.collection(Constants.COLLECTION_DONATIONS)
                .document(donationId)
                .update("status", Constants.STATUS_CANCELLED)
                .addOnSuccessListener(unused -> result.setValue(Resource.success("CANCELLED")))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public LiveData<Resource<String>> deleteDonation(@NonNull String donationId) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        firestore.collection(Constants.COLLECTION_DONATIONS)
                .document(donationId)
                .delete()
                .addOnSuccessListener(unused -> result.setValue(Resource.success("DELETED")))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    /**
     * Persists in-app notifications directly to `notifications/{broadcastId}_{uid}` for every
     * eligible active user in the target group and records honest status in `broadcasts/{id}`.
     */
    public LiveData<Resource<BroadcastResult>> sendBroadcast(@NonNull String title,
                                                             @NonNull String message,
                                                             @NonNull String targetGroup) {
        MutableLiveData<Resource<BroadcastResult>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser adminUser = firebaseAuth.getCurrentUser();
        if (adminUser == null) {
            result.setValue(Resource.error("User session expired."));
            return result;
        }

        firestore.collection(Constants.COLLECTION_USERS)
                .get()
                .addOnSuccessListener(userSnapshots -> {
                    List<String> recipientIds = new ArrayList<>();
                    for (DocumentSnapshot doc : userSnapshots.getDocuments()) {
                        User u = doc.toObject(User.class);
                        if (u == null || u.isBlocked()) {
                            continue;
                        }
                        String role = u.getRole();
                        if (Constants.ROLE_ADMIN.equals(role)) {
                            continue;
                        }
                        boolean matches = Constants.BROADCAST_TARGET_ALL.equals(targetGroup)
                                || targetGroup.equals(role);
                        if (matches) {
                            recipientIds.add(doc.getId());
                        }
                    }

                    if (recipientIds.isEmpty()) {
                        result.setValue(Resource.error("No active recipients found for the selected audience."));
                        return;
                    }

                    DocumentReference broadcastRef = firestore.collection(Constants.COLLECTION_BROADCASTS).document();
                    String broadcastId = broadcastRef.getId();
                    Timestamp now = Timestamp.now();

                    List<Task<Void>> writeTasks = new ArrayList<>();
                    for (int i = 0; i < recipientIds.size(); i += 450) {
                        int end = Math.min(i + 450, recipientIds.size());
                        WriteBatch batch = firestore.batch();
                        for (int j = i; j < end; j++) {
                            String uid = recipientIds.get(j);
                            String notifId = broadcastId + "_" + uid;
                            DocumentReference notifRef = firestore
                                    .collection(Constants.COLLECTION_NOTIFICATIONS)
                                    .document(notifId);

                            Map<String, Object> notif = new HashMap<>();
                            notif.put("id", notifId);
                            notif.put("userId", uid);
                            notif.put("title", title);
                            notif.put("message", message);
                            notif.put("type", Constants.NOTIF_TYPE_ADMIN_BROADCAST);
                            notif.put("donationId", "");
                            notif.put("requestId", "");
                            notif.put("broadcastId", broadcastId);
                            notif.put("eventKey", notifId);
                            notif.put("deliveryChannel", "IN_APP");
                            notif.put("deliveryStatus", "SAVED");
                            notif.put("isRead", false);
                            notif.put("createdAt", now);
                            batch.set(notifRef, notif);
                        }
                        writeTasks.add(batch.commit());
                    }

                    Tasks.whenAllComplete(writeTasks).addOnCompleteListener(batchTask -> {
                        boolean anyFailed = false;
                        for (Task<?> t : writeTasks) {
                            if (!t.isSuccessful()) {
                                anyFailed = true;
                                break;
                            }
                        }

                        final boolean batchFailed = anyFailed;

                        Map<String, Object> broadcastDoc = new HashMap<>();
                        broadcastDoc.put("id", broadcastId);
                        broadcastDoc.put("title", title);
                        broadcastDoc.put("message", message);
                        broadcastDoc.put("targetGroup", targetGroup);
                        broadcastDoc.put("createdBy", adminUser.getUid());
                        broadcastDoc.put("recipientCount", recipientIds.size());
                        broadcastDoc.put("status", batchFailed ? "FAILED" : "SAVED_TO_FIRESTORE");
                        broadcastDoc.put("pushSent", false);
                        broadcastDoc.put("createdAt", now);

                        broadcastRef.set(broadcastDoc)
                                .addOnSuccessListener(unused -> {
                                    if (batchFailed) {
                                        result.setValue(Resource.error(
                                                "Notification write partially failed. Please check Firestore rules and try again."));
                                    } else {
                                        result.setValue(Resource.success(
                                                new BroadcastResult(broadcastId, recipientIds.size(), true, false)));
                                    }
                                })
                                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));
                    });
                })
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public LiveData<Resource<String>> deleteReport(@NonNull String reportId) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        firestore.collection(Constants.COLLECTION_REPORTS)
                .document(reportId)
                .delete()
                .addOnSuccessListener(unused -> result.setValue(Resource.success("RESOLVED")))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public ListenerRegistration observeVerificationRequests(MutableLiveData<Resource<List<VerificationRequest>>> liveData) {
        liveData.setValue(Resource.loading());
        return firestore.collection(Constants.COLLECTION_VERIFICATION_REQUESTS)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        liveData.setValue(Resource.error(getFriendlyError(error)));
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

    public LiveData<Resource<String>> approveVerificationRequest(@NonNull VerificationRequest req) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser admin = firebaseAuth.getCurrentUser();
        String adminUid = admin != null ? admin.getUid() : "admin";
        String badge = req.getRequestedBadge() != null && !req.getRequestedBadge().isEmpty()
                ? req.getRequestedBadge() : Constants.BADGE_TRUSTED_PARTNER;

        WriteBatch batch = firestore.batch();
        DocumentReference reqRef = firestore.collection(Constants.COLLECTION_VERIFICATION_REQUESTS)
                .document(req.getId());
        Map<String, Object> reqUpdates = new HashMap<>();
        reqUpdates.put("status", Constants.VERIFICATION_APPROVED);
        reqUpdates.put("reviewedBy", adminUid);
        reqUpdates.put("reviewedAt", Timestamp.now());
        reqUpdates.put("rejectionReason", "");
        batch.update(reqRef, reqUpdates);

        DocumentReference userRef = firestore.collection(Constants.COLLECTION_USERS)
                .document(req.getUserId());
        Map<String, Object> userUpdates = new HashMap<>();
        userUpdates.put("verificationStatus", Constants.VERIFICATION_APPROVED);
        userUpdates.put("verificationBadge", badge);
        if (Constants.ROLE_NGO.equals(req.getUserRole())) {
            userUpdates.put("isApproved", true);
            userUpdates.put("ngoRejected", false);
        }
        batch.update(userRef, userUpdates);

        batch.commit()
                .addOnSuccessListener(unused -> {
                    notificationRepository.saveInAppNotification(
                            req.getUserId(),
                            "Verification Badge Approved",
                            "Congratulations! You have been awarded the \"" + badge + "\" verification badge.",
                            Constants.NOTIF_TYPE_VERIFICATION_UPDATE,
                            "",
                            "",
                            "verif_approve_" + req.getId()
                    );
                    result.setValue(Resource.success("APPROVED"));
                })
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public LiveData<Resource<String>> rejectVerificationRequest(@NonNull VerificationRequest req,
                                                                @NonNull String reason) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser admin = firebaseAuth.getCurrentUser();
        String adminUid = admin != null ? admin.getUid() : "admin";

        WriteBatch batch = firestore.batch();
        DocumentReference reqRef = firestore.collection(Constants.COLLECTION_VERIFICATION_REQUESTS)
                .document(req.getId());
        Map<String, Object> reqUpdates = new HashMap<>();
        reqUpdates.put("status", Constants.VERIFICATION_REJECTED);
        reqUpdates.put("reviewedBy", adminUid);
        reqUpdates.put("reviewedAt", Timestamp.now());
        reqUpdates.put("rejectionReason", reason);
        batch.update(reqRef, reqUpdates);

        DocumentReference userRef = firestore.collection(Constants.COLLECTION_USERS)
                .document(req.getUserId());
        batch.update(userRef, "verificationStatus", Constants.VERIFICATION_REJECTED);

        batch.commit()
                .addOnSuccessListener(unused -> {
                    notificationRepository.saveInAppNotification(
                            req.getUserId(),
                            "Verification Request Update",
                            reason,
                            Constants.NOTIF_TYPE_VERIFICATION_UPDATE,
                            "",
                            "",
                            "verif_reject_" + req.getId()
                    );
                    result.setValue(Resource.success("REJECTED"));
                })
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public ListenerRegistration observeAllFoodRequests(MutableLiveData<Resource<List<FoodRequest>>> liveData) {
        liveData.setValue(Resource.loading());
        return firestore.collection(Constants.COLLECTION_FOOD_REQUESTS)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        liveData.setValue(Resource.error(getFriendlyError(error)));
                        return;
                    }
                    List<FoodRequest> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            FoodRequest fr = doc.toObject(FoodRequest.class);
                            if (fr != null) {
                                fr.setId(doc.getId());
                                list.add(fr);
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

    public ListenerRegistration observeAllReviews(MutableLiveData<Resource<List<Review>>> liveData) {
        liveData.setValue(Resource.loading());
        return firestore.collection(Constants.COLLECTION_REVIEWS)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        liveData.setValue(Resource.error(getFriendlyError(error)));
                        return;
                    }
                    List<Review> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            Review r = doc.toObject(Review.class);
                            if (r != null) {
                                r.setId(doc.getId());
                                list.add(r);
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

    public LiveData<Resource<String>> deleteReviewAsAdmin(@NonNull Review review) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        firestore.collection(Constants.COLLECTION_REVIEWS)
                .document(review.getId())
                .delete()
                .addOnSuccessListener(unused -> recomputeUserRating(review.getTargetUserId(), result))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    private void recomputeUserRating(String targetUserId, MutableLiveData<Resource<String>> result) {
        if (targetUserId == null || targetUserId.isEmpty()) {
            result.setValue(Resource.success("DELETED"));
            return;
        }
        firestore.collection(Constants.COLLECTION_REVIEWS)
                .whereEqualTo("targetUserId", targetUserId)
                .get()
                .addOnSuccessListener(snaps -> {
                    double sum = 0.0;
                    int count = 0;
                    for (DocumentSnapshot doc : snaps.getDocuments()) {
                        Review r = doc.toObject(Review.class);
                        if (r != null && r.getRating() > 0) {
                            sum += r.getRating();
                            count++;
                        }
                    }
                    double avg = count > 0 ? Math.round((sum / count) * 10.0) / 10.0 : 0.0;
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("averageRating", avg);
                    updates.put("totalReviews", count);
                    firestore.collection(Constants.COLLECTION_USERS)
                            .document(targetUserId)
                            .update(updates)
                            .addOnSuccessListener(u -> result.setValue(Resource.success("DELETED")))
                            .addOnFailureListener(e -> result.setValue(Resource.success("DELETED")));
                })
                .addOnFailureListener(e -> result.setValue(Resource.success("DELETED")));
    }

    public LiveData<Resource<String>> setDonorFeatured(@NonNull String uid, boolean featured) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        firestore.collection(Constants.COLLECTION_USERS)
                .document(uid)
                .update("featured", featured)
                .addOnSuccessListener(unused -> result.setValue(Resource.success("UPDATED")))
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
