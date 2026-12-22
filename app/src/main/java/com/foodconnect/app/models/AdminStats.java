package com.foodconnect.app.models;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Aggregated platform metrics displayed on the Admin overview dashboard.
 */
public class AdminStats {

    private final int totalUsers;
    private final int totalDonors;
    private final int individualDonors;
    private final int businessDonors;
    private final int approvedNgos;
    private final int pendingNgos;
    private final int totalReceivers;
    private final int receiversHelped;
    private final int ngosHelped;
    private final int activeDonors;
    private final int activeReceivers;
    private final int suspendedUsers;
    private final int verifiedDonors;
    private final int verifiedNgos;
    private final int pendingVerifications;
    private final int totalDonations;
    private final int completedDonations;
    private final int pendingDonations;
    private final int expiredDonations;
    private final int urgentDonations;
    private final int expiringSoonDonations;
    private final int criticalDonations;
    private final int urgentDistributedDonations;
    private final int expiredUncollectedDonations;
    private final int pendingFoodRequests;
    private final Set<String> receiversHelpedUids;

    public AdminStats(int totalUsers,
                      int totalDonors,
                      int approvedNgos,
                      int pendingNgos,
                      int totalDonations,
                      int completedDonations,
                      int pendingDonations) {
        this(totalUsers, totalDonors, totalDonors, 0, approvedNgos, pendingNgos, 0,
                totalDonations, completedDonations, pendingDonations, 0, 0);
    }

    public AdminStats(int totalUsers,
                      int totalDonors,
                      int individualDonors,
                      int businessDonors,
                      int approvedNgos,
                      int pendingNgos,
                      int totalReceivers,
                      int totalDonations,
                      int completedDonations,
                      int pendingDonations,
                      int expiredDonations,
                      int pendingFoodRequests) {
        this(totalUsers, totalDonors, individualDonors, businessDonors, approvedNgos, pendingNgos,
                totalReceivers, 0, 0, individualDonors + businessDonors, totalReceivers, 0, 0,
                approvedNgos, pendingNgos, totalDonations, completedDonations, pendingDonations,
                expiredDonations, pendingFoodRequests, Collections.emptySet());
    }

    public AdminStats(int totalUsers,
                      int totalDonors,
                      int individualDonors,
                      int businessDonors,
                      int approvedNgos,
                      int pendingNgos,
                      int totalReceivers,
                      int receiversHelped,
                      int ngosHelped,
                      int activeDonors,
                      int activeReceivers,
                      int suspendedUsers,
                      int verifiedDonors,
                      int verifiedNgos,
                      int pendingVerifications,
                      int totalDonations,
                      int completedDonations,
                      int pendingDonations,
                      int expiredDonations,
                      int pendingFoodRequests,
                      Set<String> receiversHelpedUids) {
        this(totalUsers, totalDonors, individualDonors, businessDonors, approvedNgos, pendingNgos,
                totalReceivers, receiversHelped, ngosHelped, activeDonors, activeReceivers,
                suspendedUsers, verifiedDonors, verifiedNgos, pendingVerifications, totalDonations,
                completedDonations, pendingDonations, expiredDonations, 0, 0, 0, 0, expiredDonations,
                pendingFoodRequests, receiversHelpedUids);
    }

    public AdminStats(int totalUsers,
                      int totalDonors,
                      int individualDonors,
                      int businessDonors,
                      int approvedNgos,
                      int pendingNgos,
                      int totalReceivers,
                      int receiversHelped,
                      int ngosHelped,
                      int activeDonors,
                      int activeReceivers,
                      int suspendedUsers,
                      int verifiedDonors,
                      int verifiedNgos,
                      int pendingVerifications,
                      int totalDonations,
                      int completedDonations,
                      int pendingDonations,
                      int expiredDonations,
                      int urgentDonations,
                      int expiringSoonDonations,
                      int criticalDonations,
                      int urgentDistributedDonations,
                      int expiredUncollectedDonations,
                      int pendingFoodRequests,
                      Set<String> receiversHelpedUids) {
        this.totalUsers = totalUsers;
        this.totalDonors = totalDonors;
        this.individualDonors = individualDonors;
        this.businessDonors = businessDonors;
        this.approvedNgos = approvedNgos;
        this.pendingNgos = pendingNgos;
        this.totalReceivers = totalReceivers;
        this.receiversHelped = receiversHelped;
        this.ngosHelped = ngosHelped;
        this.activeDonors = activeDonors;
        this.activeReceivers = activeReceivers;
        this.suspendedUsers = suspendedUsers;
        this.verifiedDonors = verifiedDonors;
        this.verifiedNgos = verifiedNgos;
        this.pendingVerifications = pendingVerifications;
        this.totalDonations = totalDonations;
        this.completedDonations = completedDonations;
        this.pendingDonations = pendingDonations;
        this.expiredDonations = expiredDonations;
        this.urgentDonations = urgentDonations;
        this.expiringSoonDonations = expiringSoonDonations;
        this.criticalDonations = criticalDonations;
        this.urgentDistributedDonations = urgentDistributedDonations;
        this.expiredUncollectedDonations = expiredUncollectedDonations;
        this.pendingFoodRequests = pendingFoodRequests;
        this.receiversHelpedUids = receiversHelpedUids != null
                ? Collections.unmodifiableSet(new HashSet<>(receiversHelpedUids))
                : Collections.emptySet();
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

    public int getIndividualDonors() {
        return individualDonors;
    }

    public int getBusinessDonors() {
        return businessDonors;
    }

    public int getTotalReceivers() {
        return totalReceivers;
    }

    public int getExpiredDonations() {
        return expiredDonations;
    }

    public int getPendingFoodRequests() {
        return pendingFoodRequests;
    }

    public int getReceiversHelped() {
        return receiversHelped;
    }

    public int getNgosHelped() {
        return ngosHelped;
    }

    public int getActiveDonors() {
        return activeDonors;
    }

    public int getActiveReceivers() {
        return activeReceivers;
    }

    public int getSuspendedUsers() {
        return suspendedUsers;
    }

    public int getVerifiedDonors() {
        return verifiedDonors;
    }

    public int getVerifiedNgos() {
        return verifiedNgos;
    }

    public int getPendingVerifications() {
        return pendingVerifications;
    }

    public Set<String> getReceiversHelpedUids() {
        return receiversHelpedUids;
    }

    public int getUrgentDonations() {
        return urgentDonations;
    }

    public int getExpiringSoonDonations() {
        return expiringSoonDonations;
    }

    public int getCriticalDonations() {
        return criticalDonations;
    }

    public int getUrgentDistributedDonations() {
        return urgentDistributedDonations;
    }

    public int getExpiredUncollectedDonations() {
        return expiredUncollectedDonations;
    }
}
