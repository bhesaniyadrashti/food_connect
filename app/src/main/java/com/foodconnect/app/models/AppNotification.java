package com.foodconnect.app.models;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.PropertyName;

/**
 * Firestore model representing a user notification in `notifications/{id}`.
 */
public class AppNotification {
    private String id;
    private String userId;
    private String title;
    private String message;
    private String type;
    private String donationId;
    private String requestId;
    private String broadcastId;
    private String eventKey;
    private String deliveryChannel;
    private String deliveryStatus;
    private String senderId;
    private String priority;
    private boolean read;
    private Timestamp createdAt;
    private Timestamp readAt;
    private boolean demo;
    private String demoBatchId;

    public AppNotification() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getDonationId() {
        return donationId;
    }

    public void setDonationId(String donationId) {
        this.donationId = donationId;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getBroadcastId() {
        return broadcastId;
    }

    public void setBroadcastId(String broadcastId) {
        this.broadcastId = broadcastId;
    }

    public String getEventKey() {
        return eventKey;
    }

    public void setEventKey(String eventKey) {
        this.eventKey = eventKey;
    }

    public String getDeliveryChannel() {
        return deliveryChannel;
    }

    public void setDeliveryChannel(String deliveryChannel) {
        this.deliveryChannel = deliveryChannel;
    }

    public String getDeliveryStatus() {
        return deliveryStatus;
    }

    public void setDeliveryStatus(String deliveryStatus) {
        this.deliveryStatus = deliveryStatus;
    }

    @PropertyName("isRead")
    public boolean isRead() {
        return read;
    }

    @PropertyName("isRead")
    public void setRead(boolean read) {
        this.read = read;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public String getSenderId() {
        return senderId;
    }

    public void setSenderId(String senderId) {
        this.senderId = senderId;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public Timestamp getReadAt() {
        return readAt;
    }

    public void setReadAt(Timestamp readAt) {
        this.readAt = readAt;
    }

    @PropertyName("isDemo")
    public boolean isDemo() {
        return demo;
    }

    @PropertyName("isDemo")
    public void setDemo(boolean demo) {
        this.demo = demo;
    }

    public String getDemoBatchId() {
        return demoBatchId;
    }

    public void setDemoBatchId(String demoBatchId) {
        this.demoBatchId = demoBatchId;
    }
}
