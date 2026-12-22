package com.foodconnect.app.models;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.PropertyName;

/**
 * Firestore model representing a verification badge request in `verificationRequests/{id}`.
 */
public class VerificationRequest {
    private String id;
    private String userId;
    private String userName;
    private String userRole;
    private String donorType;
    private String businessOrOrgName;
    private String requestedBadge;
    private String regNo;
    private String documentUrl;
    private String notes;
    private String status;
    private String rejectionReason;
    private String adminComments;
    private String reviewedBy;
    private Timestamp createdAt;
    private Timestamp reviewedAt;
    private boolean demo;
    private String demoBatchId;

    public VerificationRequest() {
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

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getUserRole() {
        return userRole;
    }

    public void setUserRole(String userRole) {
        this.userRole = userRole;
    }

    public String getDonorType() {
        return donorType;
    }

    public void setDonorType(String donorType) {
        this.donorType = donorType;
    }

    public String getBusinessOrOrgName() {
        return businessOrOrgName;
    }

    public void setBusinessOrOrgName(String businessOrOrgName) {
        this.businessOrOrgName = businessOrOrgName;
    }

    public String getRequestedBadge() {
        return requestedBadge;
    }

    public void setRequestedBadge(String requestedBadge) {
        this.requestedBadge = requestedBadge;
    }

    public String getRegNo() {
        return regNo;
    }

    public void setRegNo(String regNo) {
        this.regNo = regNo;
    }

    public String getDocumentUrl() {
        return documentUrl;
    }

    public void setDocumentUrl(String documentUrl) {
        this.documentUrl = documentUrl;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public String getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(String reviewedBy) {
        this.reviewedBy = reviewedBy;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(Timestamp reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    public String getAdminComments() {
        return adminComments;
    }

    public void setAdminComments(String adminComments) {
        this.adminComments = adminComments;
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
