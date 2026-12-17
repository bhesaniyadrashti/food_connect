package com.foodconnect.app.repositories;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.Report;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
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
 * Repository for Administrator operations: monitoring users, approving/rejecting NGOs,
 * blocking/deleting users, managing all donations, broadcasting alerts, and resolving reports.
 */
public class AdminRepository {

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;

    public AdminRepository() {
        this.firebaseAuth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
    }

    public ListenerRegistration observeAllUsers(MutableLiveData<Resource<List<User>>> liveData) {
        liveData.setValue(Resource.loading());
        return firestore.collection(Constants.COLLECTION_USERS)
                .orderBy("createdAt", Query.Direction.DESCENDING)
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

        firestore.collection(Constants.COLLECTION_USERS)
                .document(ngoUid)
                .update(updates)
                .addOnSuccessListener(unused -> result.setValue(Resource.success("APPROVED")))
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

        firestore.collection(Constants.COLLECTION_USERS)
                .document(ngoUid)
                .update(updates)
                .addOnSuccessListener(unused -> result.setValue(Resource.success("REJECTED")))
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

    public LiveData<Resource<String>> sendBroadcast(@NonNull String title,
                                                    @NonNull String message,
                                                    @NonNull String targetGroup) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser adminUser = firebaseAuth.getCurrentUser();
        if (adminUser == null) {
            result.setValue(Resource.error("User session expired."));
            return result;
        }

        DocumentReference docRef = firestore.collection(Constants.COLLECTION_BROADCASTS).document();
        Map<String, Object> broadcast = new HashMap<>();
        broadcast.put("id", docRef.getId());
        broadcast.put("title", title);
        broadcast.put("message", message);
        broadcast.put("targetGroup", targetGroup);
        broadcast.put("createdBy", adminUser.getUid());
        broadcast.put("createdAt", Timestamp.now());

        docRef.set(broadcast)
                .addOnSuccessListener(unused -> result.setValue(Resource.success("SENT")))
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

    private String getFriendlyError(Exception e) {
        if (e != null && e.getMessage() != null && !e.getMessage().isEmpty()) {
            return e.getMessage();
        }
        return "An unexpected error occurred.";
    }
}
