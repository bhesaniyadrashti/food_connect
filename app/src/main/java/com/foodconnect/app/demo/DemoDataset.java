package com.foodconnect.app.demo;

import com.foodconnect.app.models.AppNotification;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.Report;
import com.foodconnect.app.models.Review;
import com.foodconnect.app.models.User;
import com.foodconnect.app.models.VerificationRequest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory container holding a complete, referentially linked demo data batch ready for
 * idempotent batched Firestore seeding and relationship validation.
 */
public class DemoDataset {

    public final String demoBatchId;
    public final List<User> users = new ArrayList<>();
    public final List<Donation> donations = new ArrayList<>();
    public final List<FoodRequest> foodRequests = new ArrayList<>();
    public final List<AppNotification> notifications = new ArrayList<>();
    public final List<Review> reviews = new ArrayList<>();
    public final List<VerificationRequest> verificationRequests = new ArrayList<>();
    public final List<Report> reports = new ArrayList<>();
    public final List<Map<String, Object>> broadcasts = new ArrayList<>();

    public DemoDataset(String demoBatchId) {
        this.demoBatchId = demoBatchId;
    }

    public int totalDocumentCount() {
        return users.size()
                + donations.size()
                + foodRequests.size()
                + notifications.size()
                + reviews.size()
                + verificationRequests.size()
                + reports.size()
                + broadcasts.size();
    }

    public Map<String, Integer> getDonationStatusCounts() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Donation d : donations) {
            String st = d.getStatus() != null ? d.getStatus() : "Unknown";
            counts.put(st, counts.getOrDefault(st, 0) + 1);
        }
        return counts;
    }

    public Map<String, Integer> getRequestStatusCounts() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (FoodRequest r : foodRequests) {
            String st = r.getStatus() != null ? r.getStatus() : "Unknown";
            counts.put(st, counts.getOrDefault(st, 0) + 1);
        }
        return counts;
    }
}
