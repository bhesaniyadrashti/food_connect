package com.foodconnect.app.repositories;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.MutableLiveData;

import com.foodconnect.app.models.AppNotification;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repository for persisting, deduplicating, observing, and marking user notifications in Cloud Firestore.
 */
public class NotificationRepository {

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;

    public NotificationRepository() {
        this.firebaseAuth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
    }

    /**
     * Observes the current user's notifications without requiring a composite index
     * (filters by userId and sorts by createdAt descending in memory).
     */
    public ListenerRegistration observeMyNotifications(MutableLiveData<Resource<List<AppNotification>>> liveData) {
        liveData.setValue(Resource.loading());

        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null) {
            liveData.setValue(Resource.error("User session expired."));
            return null;
        }

        return firestore.collection(Constants.COLLECTION_NOTIFICATIONS)
                .whereEqualTo("userId", user.getUid())
                .limit(150)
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
                    Collections.sort(items, (a, b) -> {
                        long ta = a.getCreatedAt() != null ? a.getCreatedAt().toDate().getTime() : 0L;
                        long tb = b.getCreatedAt() != null ? b.getCreatedAt().toDate().getTime() : 0L;
                        return Long.compare(tb, ta);
                    });
                    liveData.setValue(Resource.success(items));
                });
    }

    /**
     * Writes an in-app notification document directly into Firestore.
     * Passing a non-empty eventKey uses it as the document ID to prevent duplicate notifications.
     */
    public void saveInAppNotification(@NonNull String targetUserId,
                                      @NonNull String title,
                                      @NonNull String message,
                                      @NonNull String type,
                                      @Nullable String donationId,
                                      @Nullable String requestId,
                                      @Nullable String eventKey) {
        saveInAppNotification(targetUserId, title, message, type, donationId, requestId, eventKey, Constants.NOTIF_PRIORITY_NORMAL);
    }

    public void saveInAppNotification(@NonNull String targetUserId,
                                      @NonNull String title,
                                      @NonNull String message,
                                      @NonNull String type,
                                      @Nullable String donationId,
                                      @Nullable String requestId,
                                      @Nullable String eventKey,
                                      @NonNull String priority) {
        if (targetUserId.isEmpty()) {
            return;
        }
        DocumentReference ref = (eventKey != null && !eventKey.isEmpty())
                ? firestore.collection(Constants.COLLECTION_NOTIFICATIONS).document(sanitizeDocId(eventKey))
                : firestore.collection(Constants.COLLECTION_NOTIFICATIONS).document();

        Map<String, Object> payload = new HashMap<>();
        payload.put("id", ref.getId());
        payload.put("userId", targetUserId);
        payload.put("title", title);
        payload.put("message", message);
        payload.put("type", type);
        payload.put("donationId", donationId != null ? donationId : "");
        payload.put("requestId", requestId != null ? requestId : "");
        payload.put("eventKey", eventKey != null ? eventKey : "");
        payload.put("priority", priority);
        payload.put("deliveryChannel", "IN_APP");
        payload.put("deliveryStatus", "SAVED");
        payload.put("isRead", false);
        payload.put("createdAt", Timestamp.now());

        ref.set(payload);
    }

    /**
     * Notifies multiple target user IDs in chunks of 450 inside Firestore WriteBatches.
     */
    public void saveBatchNotifications(@NonNull List<String> targetUserIds,
                                       @NonNull String title,
                                       @NonNull String message,
                                       @NonNull String type,
                                       @Nullable String donationId,
                                       @Nullable String eventPrefix) {
        saveBatchNotifications(targetUserIds, title, message, type, donationId, eventPrefix, Constants.NOTIF_PRIORITY_NORMAL);
    }

    public void saveBatchNotifications(@NonNull List<String> targetUserIds,
                                       @NonNull String title,
                                       @NonNull String message,
                                       @NonNull String type,
                                       @Nullable String donationId,
                                       @Nullable String eventPrefix,
                                       @NonNull String priority) {
        if (targetUserIds.isEmpty()) {
            return;
        }
        Timestamp now = Timestamp.now();
        for (int i = 0; i < targetUserIds.size(); i += 450) {
            int end = Math.min(i + 450, targetUserIds.size());
            WriteBatch batch = firestore.batch();
            for (int j = i; j < end; j++) {
                String uid = targetUserIds.get(j);
                if (uid == null || uid.isEmpty()) {
                    continue;
                }
                String docKey = (eventPrefix != null && !eventPrefix.isEmpty())
                        ? sanitizeDocId(eventPrefix + "_" + uid)
                        : null;
                DocumentReference ref = docKey != null
                        ? firestore.collection(Constants.COLLECTION_NOTIFICATIONS).document(docKey)
                        : firestore.collection(Constants.COLLECTION_NOTIFICATIONS).document();

                Map<String, Object> payload = new HashMap<>();
                payload.put("id", ref.getId());
                payload.put("userId", uid);
                payload.put("title", title);
                payload.put("message", message);
                payload.put("type", type);
                payload.put("donationId", donationId != null ? donationId : "");
                payload.put("requestId", "");
                payload.put("eventKey", docKey != null ? docKey : "");
                payload.put("priority", priority);
                payload.put("deliveryChannel", "IN_APP");
                payload.put("deliveryStatus", "SAVED");
                payload.put("isRead", false);
                payload.put("createdAt", now);
                batch.set(ref, payload);
            }
            batch.commit();
        }
    }

    public void markAsRead(@NonNull String notificationId) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("isRead", true);
        updates.put("deliveryStatus", "READ");
        updates.put("readAt", Timestamp.now());
        firestore.collection(Constants.COLLECTION_NOTIFICATIONS)
                .document(notificationId)
                .update(updates);
    }

    public void markAllAsRead(@NonNull List<AppNotification> notifications) {
        WriteBatch batch = firestore.batch();
        Timestamp now = Timestamp.now();
        boolean hasUnread = false;
        for (AppNotification n : notifications) {
            if (!n.isRead() && n.getId() != null && !n.getId().isEmpty()) {
                Map<String, Object> updates = new HashMap<>();
                updates.put("isRead", true);
                updates.put("deliveryStatus", "READ");
                updates.put("readAt", now);
                batch.update(
                        firestore.collection(Constants.COLLECTION_NOTIFICATIONS).document(n.getId()),
                        updates
                );
                hasUnread = true;
            }
        }
        if (hasUnread) {
            batch.commit();
        }
    }

    private String sanitizeDocId(String raw) {
        return raw.replaceAll("[^A-Za-z0-9_-]", "_");
    }
}
