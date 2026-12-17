package com.foodconnect.app.repositories;

import androidx.annotation.NonNull;
import androidx.lifecycle.MutableLiveData;

import com.foodconnect.app.models.AppNotification;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.List;

/**
 * Repository for reading user notifications and marking notifications as read.
 */
public class NotificationRepository {

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;

    public NotificationRepository() {
        this.firebaseAuth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
    }

    public ListenerRegistration observeMyNotifications(MutableLiveData<Resource<List<AppNotification>>> liveData) {
        liveData.setValue(Resource.loading());

        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null) {
            liveData.setValue(Resource.error("User session expired."));
            return null;
        }

        return firestore.collection(Constants.COLLECTION_NOTIFICATIONS)
                .whereEqualTo("userId", user.getUid())
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        liveData.setValue(Resource.error(
                                error.getMessage() != null ? error.getMessage() : "Failed to load notifications."));
                        return;
                    }
                    List<AppNotification> items = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            AppNotification item = doc.toObject(AppNotification.class);
                            if (item != null) {
                                item.setId(doc.getId());
                                items.add(item);
                            }
                        }
                    }
                    liveData.setValue(Resource.success(items));
                });
    }

    public void markAsRead(@NonNull String notificationId) {
        firestore.collection(Constants.COLLECTION_NOTIFICATIONS)
                .document(notificationId)
                .update("isRead", true);
    }

    public void markAllAsRead(@NonNull List<AppNotification> notifications) {
        WriteBatch batch = firestore.batch();
        boolean hasUnread = false;
        for (AppNotification n : notifications) {
            if (!n.isRead() && n.getId() != null && !n.getId().isEmpty()) {
                batch.update(
                        firestore.collection(Constants.COLLECTION_NOTIFICATIONS).document(n.getId()),
                        "isRead",
                        true
                );
                hasUnread = true;
            }
        }
        if (hasUnread) {
            batch.commit();
        }
    }
}
