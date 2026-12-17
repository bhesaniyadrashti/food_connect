package com.foodconnect.app.models;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.PropertyName;

/**
 * Firestore model representing a user in the `users/{uid}` collection.
 * Supports DONOR, NGO, and ADMIN roles.
 */
public class User {
    private String uid;
    private String name;
    private String email;
    private String phone;
    private String role;
    private String address;
    private String photoUrl;
    private String fcmToken;
    private boolean approved;
    private boolean blocked;
    private Timestamp createdAt;

    // NGO-specific verification and location fields
    private String regNo;
    private String certificateUrl;
    private boolean ngoRejected;
    private String rejectionReason;
    private double latitude;
    private double longitude;

    /**
     * Required empty constructor for Firestore deserialization.
     */
    public User() {
    }

    public User(String uid, String name, String email, String phone, String role,
                boolean approved, boolean blocked, Timestamp createdAt) {
        this.uid = uid;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.role = role;
        this.address = "";
        this.photoUrl = "";
        this.fcmToken = "";
        this.approved = approved;
        this.blocked = blocked;
        this.createdAt = createdAt;
        this.regNo = "";
        this.certificateUrl = "";
    }

    public String getUid() {
        return uid;
    }

    public void setUid(String uid) {
        this.uid = uid;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getPhotoUrl() {
        return photoUrl;
    }

    public void setPhotoUrl(String photoUrl) {
        this.photoUrl = photoUrl;
    }

    public String getFcmToken() {
        return fcmToken;
    }

    public void setFcmToken(String fcmToken) {
        this.fcmToken = fcmToken;
    }

    @PropertyName("isApproved")
    public boolean isApproved() {
        return approved;
    }

    @PropertyName("isApproved")
    public void setApproved(boolean approved) {
        this.approved = approved;
    }

    @PropertyName("isBlocked")
    public boolean isBlocked() {
        return blocked;
    }

    @PropertyName("isBlocked")
    public void setBlocked(boolean blocked) {
        this.blocked = blocked;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public String getRegNo() {
        return regNo;
    }

    public void setRegNo(String regNo) {
        this.regNo = regNo;
    }

    public String getCertificateUrl() {
        return certificateUrl;
    }

    public void setCertificateUrl(String certificateUrl) {
        this.certificateUrl = certificateUrl;
    }

    public boolean isNgoRejected() {
        return ngoRejected;
    }

    public void setNgoRejected(boolean ngoRejected) {
        this.ngoRejected = ngoRejected;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }
}
