package com.foodconnect.app.models;

import com.foodconnect.app.utils.Constants;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.PropertyName;

/**
 * Firestore model representing a user in `users/{uid}` across
 * DONOR (Individual or Business), NGO, RECEIVER, and ADMIN roles.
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
    private String city;

    // Donor Identity (Individual vs Hotel/Restaurant/Business)
    private String donorType;
    private String businessName;
    private String businessType;
    private String businessDescription;
    private String businessAddress;
    private String businessLogoUrl;

    // Verification Badges & Organic Metrics
    private String verificationBadge;
    private String verificationStatus;
    private double averageRating;
    private int totalReviews;
    private int totalDonations;
    private int completedDonations;
    private int totalQuantityDonated;
    private boolean featured;

    // Optional rich profile & demo tagging fields
    private String description;
    private String openingHours;
    private String serviceArea;
    private boolean demo;
    private String demoBatchId;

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
        this.donorType = Constants.DONOR_TYPE_INDIVIDUAL;
        this.businessName = "";
        this.businessType = "";
        this.businessDescription = "";
        this.businessAddress = "";
        this.businessLogoUrl = "";
        this.verificationBadge = "";
        this.verificationStatus = Constants.VERIFICATION_NONE;
        this.city = "";
    }

    @Exclude
    public String getDisplayIdentity() {
        if (Constants.ROLE_DONOR.equals(role)
                && Constants.DONOR_TYPE_BUSINESS.equals(donorType)
                && businessName != null && !businessName.trim().isEmpty()) {
            return businessName.trim();
        }
        return name != null ? name : "";
    }

    @Exclude
    public boolean isBusinessDonor() {
        return Constants.ROLE_DONOR.equals(role)
                && Constants.DONOR_TYPE_BUSINESS.equals(donorType);
    }

    @Exclude
    public String getEffectiveAvatarUrl() {
        if (isBusinessDonor() && businessLogoUrl != null && !businessLogoUrl.isEmpty()) {
            return businessLogoUrl;
        }
        return photoUrl != null ? photoUrl : "";
    }

    @Exclude
    public String getEffectiveAddress() {
        if (isBusinessDonor() && businessAddress != null && !businessAddress.trim().isEmpty()) {
            return businessAddress.trim();
        }
        return address != null ? address : "";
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

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getDonorType() {
        return donorType;
    }

    public void setDonorType(String donorType) {
        this.donorType = donorType;
    }

    public String getBusinessName() {
        return businessName;
    }

    public void setBusinessName(String businessName) {
        this.businessName = businessName;
    }

    public String getBusinessType() {
        return businessType;
    }

    public void setBusinessType(String businessType) {
        this.businessType = businessType;
    }

    public String getBusinessDescription() {
        return businessDescription;
    }

    public void setBusinessDescription(String businessDescription) {
        this.businessDescription = businessDescription;
    }

    public String getBusinessAddress() {
        return businessAddress;
    }

    public void setBusinessAddress(String businessAddress) {
        this.businessAddress = businessAddress;
    }

    public String getBusinessLogoUrl() {
        return businessLogoUrl;
    }

    public void setBusinessLogoUrl(String businessLogoUrl) {
        this.businessLogoUrl = businessLogoUrl;
    }

    public String getVerificationBadge() {
        return verificationBadge;
    }

    public void setVerificationBadge(String verificationBadge) {
        this.verificationBadge = verificationBadge;
    }

    public String getVerificationStatus() {
        return verificationStatus;
    }

    public void setVerificationStatus(String verificationStatus) {
        this.verificationStatus = verificationStatus;
    }

    public double getAverageRating() {
        return averageRating;
    }

    public void setAverageRating(double averageRating) {
        this.averageRating = averageRating;
    }

    public int getTotalReviews() {
        return totalReviews;
    }

    public void setTotalReviews(int totalReviews) {
        this.totalReviews = totalReviews;
    }

    public int getTotalDonations() {
        return totalDonations;
    }

    public void setTotalDonations(int totalDonations) {
        this.totalDonations = totalDonations;
    }

    public int getCompletedDonations() {
        return completedDonations;
    }

    public void setCompletedDonations(int completedDonations) {
        this.completedDonations = completedDonations;
    }

    public int getTotalQuantityDonated() {
        return totalQuantityDonated;
    }

    public void setTotalQuantityDonated(int totalQuantityDonated) {
        this.totalQuantityDonated = totalQuantityDonated;
    }

    public boolean isFeatured() {
        return featured;
    }

    public void setFeatured(boolean featured) {
        this.featured = featured;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getOpeningHours() {
        return openingHours;
    }

    public void setOpeningHours(String openingHours) {
        this.openingHours = openingHours;
    }

    public String getServiceArea() {
        return serviceArea;
    }

    public void setServiceArea(String serviceArea) {
        this.serviceArea = serviceArea;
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
