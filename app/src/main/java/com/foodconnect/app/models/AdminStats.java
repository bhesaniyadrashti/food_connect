package com.foodconnect.app.models;

/**
 * Aggregated platform metrics displayed on the Admin overview dashboard.
 */
public class AdminStats {

    private final int totalUsers;
    private final int totalDonors;
    private final int approvedNgos;
    private final int pendingNgos;
    private final int totalDonations;
    private final int completedDonations;
    private final int pendingDonations;

    public AdminStats(int totalUsers,
                      int totalDonors,
                      int approvedNgos,
                      int pendingNgos,
                      int totalDonations,
                      int completedDonations,
                      int pendingDonations) {
        this.totalUsers = totalUsers;
        this.totalDonors = totalDonors;
        this.approvedNgos = approvedNgos;
        this.pendingNgos = pendingNgos;
        this.totalDonations = totalDonations;
        this.completedDonations = completedDonations;
        this.pendingDonations = pendingDonations;
    }

    public int getTotalUsers() {
        return totalUsers;
    }

    public int getTotalDonors() {
        return totalDonors;
    }

    public int getApprovedNgos() {
        return approvedNgos;
    }

    public int getPendingNgos() {
        return pendingNgos;
    }

    public int getTotalDonations() {
        return totalDonations;
    }

    public int getCompletedDonations() {
        return completedDonations;
    }

    public int getPendingDonations() {
        return pendingDonations;
    }
}
