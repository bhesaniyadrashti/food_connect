package com.foodconnect.app.models;

import com.google.firebase.Timestamp;

/**
 * Firestore model representing a food donation in `donations/{id}`.
 */
public class Donation {
    private String id;
    private String donorId;
    private String title;
    private String description;
    private String foodType;
    private int quantity;
    private Timestamp packedTime;
    private Timestamp expiryTime;
    private String imageUrl;
    private double latitude;
    private double longitude;
    private String address;
    private String status;
    private String acceptedBy;
    private float ngoRating;
    private String ngoReview;
    private Timestamp createdAt;

    public Donation() {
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

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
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
}
