package com.foodconnect.app.models;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.PropertyName;

/**
 * Firestore model representing a bidirectional rating & review in `reviews/{id}`.
 * Document ID uses `{requestId}_{reviewerId}` to prevent duplicate reviews per transaction.
 */
public class Review {
    private String id;
    private String donationId;
    private String requestId;
    private String reviewerId;
    private String reviewerName;
    private String reviewerRole;
    private String targetUserId;
    private String targetName;
    private float rating;
    private String comment;
    private String category;
    private Timestamp createdAt;
    private boolean demo;
    private String demoBatchId;

    public Review() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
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

    public String getReviewerId() {
        return reviewerId;
    }

    public void setReviewerId(String reviewerId) {
        this.reviewerId = reviewerId;
    }

    public String getReviewerName() {
        return reviewerName;
    }

    public void setReviewerName(String reviewerName) {
        this.reviewerName = reviewerName;
    }

    public String getReviewerRole() {
        return reviewerRole;
    }

    public void setReviewerRole(String reviewerRole) {
        this.reviewerRole = reviewerRole;
    }

    public String getTargetUserId() {
        return targetUserId;
    }

    public void setTargetUserId(String targetUserId) {
        this.targetUserId = targetUserId;
    }

    public String getTargetName() {
        return targetName;
    }

    public void setTargetName(String targetName) {
        this.targetName = targetName;
    }

    public float getRating() {
        return rating;
    }

    public void setRating(float rating) {
        this.rating = rating;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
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
