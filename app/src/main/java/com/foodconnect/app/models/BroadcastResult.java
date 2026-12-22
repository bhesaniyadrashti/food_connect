package com.foodconnect.app.models;

/**
 * Result summary of an Admin broadcast operation distinguishing Firestore persistence
 * from optional FCM push delivery.
 */
public class BroadcastResult {
    private final String broadcastId;
    private final int recipientCount;
    private final boolean savedToFirestore;
    private final boolean pushSent;

    public BroadcastResult(String broadcastId, int recipientCount, boolean savedToFirestore, boolean pushSent) {
        this.broadcastId = broadcastId;
        this.recipientCount = recipientCount;
        this.savedToFirestore = savedToFirestore;
        this.pushSent = pushSent;
    }

    public String getBroadcastId() {
        return broadcastId;
    }

    public int getRecipientCount() {
        return recipientCount;
    }

    public boolean isSavedToFirestore() {
        return savedToFirestore;
    }

    public boolean isPushSent() {
        return pushSent;
    }
}
