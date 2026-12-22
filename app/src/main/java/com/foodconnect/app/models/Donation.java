package com.foodconnect.app.models;

import com.foodconnect.app.utils.Constants;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.PropertyName;

/**
 * Firestore model representing a food donation in `donations/{id}` with partial quantity
 * tracking, donor identity metadata, food category/unit, and full lifecycle status.
 */
public class Donation {
    private String id;
    private String donorId;
    private String donorDisplayName;
    private String donorType;
    private String donorVerifiedBadge;
    private double donorAverageRating;

    private String title;
    private String description;
    private String foodType;
    private String foodCategory;

    // Quantity & unit tracking (keeps legacy `quantity` synced with `totalQuantity`)
    private int quantity;
    private int totalQuantity;
    private int reservedQuantity;
    private int availableQuantity;
    private int completedQuantity;
    private String unit;
    private int requestCount;
    private int pendingRequestCount;

    private Timestamp packedTime;
    private Timestamp expiryTime;
    private Timestamp pickupDeadline;
    private String imageUrl;
    private double latitude;
    private double longitude;
    private String city;
    private String address;
    private String status;
    private String acceptedBy;
    private float ngoRating;
    private String ngoReview;
    private Timestamp createdAt;
    private Timestamp updatedAt;
    private boolean urgent;
    private boolean urgentAlertSent;
    private boolean expiringSoonAlertSent;
    private boolean criticalAlertSent;
    private boolean expiredAlertSent;
    private String pickupInstructions;
    private String contactPhone;
    private boolean demo;
    private String demoBatchId;

    public Donation() {
    }

    @Exclude
    public int getEffectiveTotalQuantity() {
        return totalQuantity > 0 ? totalQuantity : Math.max(0, quantity);
    }

    @Exclude
    public int getEffectiveReservedQuantity() {
        return Math.max(0, reservedQuantity);
    }

    @Exclude
    public int getEffectiveAvailableQuantity() {
        if (totalQuantity > 0) {
            return Math.max(0, availableQuantity);
        }
        // Legacy donation fallback before partial quantity fields existed
        if (Constants.STATUS_AVAILABLE.equals(status)
                || Constants.STATUS_REQUEST_RECEIVED.equals(status)) {
            return Math.max(0, quantity);
        }
        return 0;
    }

    @Exclude
    public String getEffectiveUnit() {
        return (unit != null && !unit.trim().isEmpty()) ? unit : "Meals";
    }

    @Exclude
    public String getEffectiveCategory() {
        return (foodCategory != null && !foodCategory.trim().isEmpty()) ? foodCategory : "Cooked Meals";
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getDonorId() {
        return donorId;
    }

    public void setDonorId(String donorId) {
        this.donorId = donorId;
    }

    public String getDonorDisplayName() {
        return donorDisplayName;
    }

    public void setDonorDisplayName(String donorDisplayName) {
        this.donorDisplayName = donorDisplayName;
    }

    public String getDonorType() {
        return donorType;
    }

    public void setDonorType(String donorType) {
        this.donorType = donorType;
    }

    public String getDonorVerifiedBadge() {
        return donorVerifiedBadge;
    }

    public void setDonorVerifiedBadge(String donorVerifiedBadge) {
        this.donorVerifiedBadge = donorVerifiedBadge;
    }

    public double getDonorAverageRating() {
        return donorAverageRating;
    }

    public void setDonorAverageRating(double donorAverageRating) {
        this.donorAverageRating = donorAverageRating;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getFoodType() {
        return foodType;
    }

    public void setFoodType(String foodType) {
        this.foodType = foodType;
    }

    public String getFoodCategory() {
        return foodCategory;
    }

    public void setFoodCategory(String foodCategory) {
        this.foodCategory = foodCategory;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public int getTotalQuantity() {
        return totalQuantity;
    }

    public void setTotalQuantity(int totalQuantity) {
        this.totalQuantity = totalQuantity;
    }

    public int getReservedQuantity() {
        return reservedQuantity;
    }

    public void setReservedQuantity(int reservedQuantity) {
        this.reservedQuantity = reservedQuantity;
    }

    public int getAvailableQuantity() {
        return availableQuantity;
    }

    public void setAvailableQuantity(int availableQuantity) {
        this.availableQuantity = availableQuantity;
    }

    public int getCompletedQuantity() {
        return completedQuantity;
    }

    public void setCompletedQuantity(int completedQuantity) {
        this.completedQuantity = completedQuantity;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public int getRequestCount() {
        return requestCount;
    }

    public void setRequestCount(int requestCount) {
        this.requestCount = requestCount;
    }

    public int getPendingRequestCount() {
        return pendingRequestCount;
    }

    public void setPendingRequestCount(int pendingRequestCount) {
        this.pendingRequestCount = pendingRequestCount;
    }

    public Timestamp getPackedTime() {
        return packedTime;
    }

    public void setPackedTime(Timestamp packedTime) {
        this.packedTime = packedTime;
    }

    public Timestamp getExpiryTime() {
        return expiryTime;
    }

    public void setExpiryTime(Timestamp expiryTime) {
        this.expiryTime = expiryTime;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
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

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getAcceptedBy() {
        return acceptedBy;
    }

    public void setAcceptedBy(String acceptedBy) {
        this.acceptedBy = acceptedBy;
    }

    public float getNgoRating() {
        return ngoRating;
    }

    public void setNgoRating(float ngoRating) {
        this.ngoRating = ngoRating;
    }

    public String getNgoReview() {
        return ngoReview;
    }

    public void setNgoReview(String ngoReview) {
        this.ngoReview = ngoReview;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Timestamp updatedAt) {
        this.updatedAt = updatedAt;
    }

    public boolean isUrgentAlertSent() {
        return urgentAlertSent;
    }

    public void setUrgentAlertSent(boolean urgentAlertSent) {
        this.urgentAlertSent = urgentAlertSent;
    }

    @PropertyName("isUrgent")
    public boolean isUrgent() {
        return urgent;
    }

    @PropertyName("isUrgent")
    public void setUrgent(boolean urgent) {
        this.urgent = urgent;
    }

    public Timestamp getPickupDeadline() {
        return pickupDeadline;
    }

    public void setPickupDeadline(Timestamp pickupDeadline) {
        this.pickupDeadline = pickupDeadline;
    }

    public boolean isExpiringSoonAlertSent() {
        return expiringSoonAlertSent;
    }

    public void setExpiringSoonAlertSent(boolean expiringSoonAlertSent) {
        this.expiringSoonAlertSent = expiringSoonAlertSent;
    }

    public boolean isCriticalAlertSent() {
        return criticalAlertSent;
    }

    public void setCriticalAlertSent(boolean criticalAlertSent) {
        this.criticalAlertSent = criticalAlertSent;
    }

    public boolean isExpiredAlertSent() {
        return expiredAlertSent;
    }

    public void setExpiredAlertSent(boolean expiredAlertSent) {
        this.expiredAlertSent = expiredAlertSent;
    }

    public String getPickupInstructions() {
        return pickupInstructions;
    }

    public void setPickupInstructions(String pickupInstructions) {
        this.pickupInstructions = pickupInstructions;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public void setContactPhone(String contactPhone) {
        this.contactPhone = contactPhone;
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
