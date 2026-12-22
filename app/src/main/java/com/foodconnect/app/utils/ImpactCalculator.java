package com.foodconnect.app.utils;

import androidx.annotation.NonNull;

import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.User;
import com.foodconnect.app.models.VerificationRequest;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Pure, unit-testable calculator for role-based Food Donation Impact Dashboards
 * across Admin, Individual/Business Donor, NGO, and Individual Receiver roles.
 *
 * All distribution statistics count strictly COMPLETED transactions and completed
 * quantities (never pending, rejected, cancelled, or expired requests).
 */
public final class ImpactCalculator {

    public static final int RANGE_ALL = 0;
    public static final int RANGE_WEEK = 1;
    public static final int RANGE_MONTH = 2;
    public static final int RANGE_3_MONTHS = 3;
    public static final int RANGE_YEAR = 4;
    public static final int RANGE_CUSTOM = 5;

    // Transparent waste-prevention estimation weights (kg per completed unit)
    public static final double KG_PER_MEAL_OR_PLATE = 0.40;
    public static final double KG_PER_PACKET_OR_BOX = 0.35;
    public static final double KG_PER_PIECE = 0.15;

    private ImpactCalculator() {
    }

    public static class BarEntry {
        public final String label;
        public final double value;

        public BarEntry(String label, double value) {
            this.label = label;
            this.value = value;
        }
    }

    public static class DonorContributionRow {
        public final String donorId;
        public final String donorName;
        public final String donorTypeLabel;
        public final String verifiedBadge;
        public final double donorRating;
        public final int completedTransactions;
        public final int totalUnitsCompleted;
        public final Map<String, Integer> unitBreakdown;
        public final String sampleFoodTitle;
        public final long lastCompletedMs;

        public DonorContributionRow(String donorId,
                                      String donorName,
                                      String donorTypeLabel,
                                      String verifiedBadge,
                                      double donorRating,
                                      int completedTransactions,
                                      int totalUnitsCompleted,
                                      Map<String, Integer> unitBreakdown,
                                      String sampleFoodTitle,
                                      long lastCompletedMs) {
            this.donorId = donorId;
            this.donorName = donorName;
            this.donorTypeLabel = donorTypeLabel;
            this.verifiedBadge = verifiedBadge;
            this.donorRating = donorRating;
            this.completedTransactions = completedTransactions;
            this.totalUnitsCompleted = totalUnitsCompleted;
            this.unitBreakdown = unitBreakdown;
            this.sampleFoodTitle = sampleFoodTitle;
            this.lastCompletedMs = lastCompletedMs;
        }

        public String formatUnitsSummary() {
            if (unitBreakdown.isEmpty()) return totalUnitsCompleted + " units";
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, Integer> e : unitBreakdown.entrySet()) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(e.getValue()).append(" ").append(e.getKey());
            }
            return sb.toString();
        }
    }

    public static class AdminImpactMetrics {
        public int totalRegisteredUsers;
        public int totalIndividualDonors;
        public int totalBusinessDonors;
        public int totalRegisteredNgos;
        public int totalRegisteredReceivers;
        public int activeDonors;
        public int activeNgos;
        public int activeReceivers;
        public int suspendedUsers;
        public int verifiedDonors;
        public int verifiedNgos;
        public int pendingVerificationRequests;

        public int totalDonations;
        public int completedDonations;
        public int activeDonations;
        public int expiredDonations;
        public int urgentDonations;
        public int expiringSoonDonations;
        public int criticalDonations;
        public int urgentDistributedDonations;
        public int expiredUncollectedDonations;
        public int totalFoodRequests;
        public int completedRequests;
        public int pendingRequests;
        public int rejectedRequests;

        public int totalMealsDistributed;
        public Map<String, Integer> completedByUnit = new LinkedHashMap<>();
        public double estimatedFoodWastePreventedKg;

        public int receiversHelped;
        public int ngosHelped;
        public final Set<String> receiversHelpedUids = new HashSet<>();
        public final Set<String> ngosHelpedUids = new HashSet<>();

        public int monthlyDonations;
        public int yearlyDonations;
        public int monthlyMealsDistributed;
        public int yearlyMealsDistributed;

        public final List<BarEntry> monthlyDonationsChart = new ArrayList<>();
        public final List<BarEntry> monthlyMealsChart = new ArrayList<>();
        public final List<BarEntry> categoryChart = new ArrayList<>();
        public final List<BarEntry> rolesChart = new ArrayList<>();
    }

    public static class DonorImpactMetrics {
        public boolean isBusinessDonor;
        public String donorIdentity;
        public int totalDonationsPublished;
        public int completedDonations;
        public int activeDonations;
        public int expiredDonations;
        public int cancelledDonations;
        public int pendingRequests;
        public int acceptedRequests;
        public int completedPickups;
        public int completedMealsDistributed;
        public final Map<String, Integer> completedByUnit = new LinkedHashMap<>();
        public double estimatedWastePreventedKg;
        public int ngosHelped;
        public int receiversHelped;
        public double averageRating;
        public int monthlyCompletedTransactions;
        public int yearlyCompletedTransactions;
        public int monthlyDonations;
        public int yearlyDonations;
        public final List<FoodRequest> recentCompletedTransactions = new ArrayList<>();
        public final List<BarEntry> monthlyChart = new ArrayList<>();
    }

    public static class NgoImpactMetrics {
        public int totalRequests;
        public int acceptedRequests;
        public int completedPickups;
        public int pendingRequests;
        public int rejectedRequests;
        public int cancelledRequests;
        public int totalMealsReceived;
        public final Map<String, Integer> receivedByUnit = new LinkedHashMap<>();
        public int donorsSupportedBy;
        public int businessDonorsSupportedBy;
        public int monthlyPickups;
        public int yearlyPickups;
        public int monthlyMealsReceived;
        public int yearlyMealsReceived;
        public final List<DonorContributionRow> donorContributions = new ArrayList<>();
        public final List<FoodRequest> recentCompletedPickups = new ArrayList<>();
        public final List<BarEntry> monthlyChart = new ArrayList<>();
    }

    public static class ReceiverImpactMetrics {
        public int totalRequests;
        public int acceptedRequests;
        public int completedRequests;
        public int pendingRequests;
        public int rejectedRequests;
        public int cancelledRequests;
        public int totalMealsReceived;
        public final Map<String, Integer> receivedByUnit = new LinkedHashMap<>();
        public int donorsWhoHelped;
        public int monthlyCompleted;
        public int yearlyCompleted;
        public int monthlyMealsReceived;
        public int yearlyMealsReceived;
        public final List<DonorContributionRow> donorHistory = new ArrayList<>();
        public final List<FoodRequest> recentCompleted = new ArrayList<>();
        public final List<BarEntry> monthlyChart = new ArrayList<>();
    }

    public static long[] resolveDateBounds(int rangeType, long customStartMs, long customEndMs, long nowMs) {
        if (rangeType == RANGE_CUSTOM && customStartMs > 0 && customEndMs >= customStartMs) {
            return new long[]{customStartMs, customEndMs};
        }
        if (rangeType == RANGE_ALL) {
            return new long[]{0L, Long.MAX_VALUE};
        }
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMs);
        if (rangeType == RANGE_WEEK) {
            return new long[]{nowMs - TimeUnit.DAYS.toMillis(7), nowMs};
        } else if (rangeType == RANGE_MONTH) {
            cal.set(Calendar.DAY_OF_MONTH, 1);
            zeroTimeOfDay(cal);
            return new long[]{cal.getTimeInMillis(), nowMs};
        } else if (rangeType == RANGE_3_MONTHS) {
            return new long[]{nowMs - TimeUnit.DAYS.toMillis(90), nowMs};
        } else if (rangeType == RANGE_YEAR) {
            cal.set(Calendar.DAY_OF_YEAR, 1);
            zeroTimeOfDay(cal);
            return new long[]{cal.getTimeInMillis(), nowMs};
        }
        return new long[]{0L, Long.MAX_VALUE};
    }

    public static AdminImpactMetrics computeAdminImpact(@NonNull List<User> users,
                                                          @NonNull List<Donation> donations,
                                                          @NonNull List<FoodRequest> requests,
                                                          @NonNull List<VerificationRequest> verifications,
                                                          long startMs,
                                                          long endMs,
                                                          long nowMs) {
        AdminImpactMetrics m = new AdminImpactMetrics();
        Map<String, User> userById = new HashMap<>();

        for (User u : users) {
            if (u == null) continue;
            if (u.getUid() != null) userById.put(u.getUid(), u);
            m.totalRegisteredUsers++;
            if (u.isBlocked()) {
                m.suspendedUsers++;
            }
            boolean isVerified = u.getVerificationBadge() != null && !u.getVerificationBadge().trim().isEmpty();
            String role = u.getRole();
            if (Constants.ROLE_DONOR.equals(role)) {
                if (u.isBusinessDonor()) m.totalBusinessDonors++;
                else m.totalIndividualDonors++;
                if (!u.isBlocked()) m.activeDonors++;
                if (isVerified) m.verifiedDonors++;
            } else if (Constants.ROLE_NGO.equals(role)) {
                m.totalRegisteredNgos++;
                if (!u.isBlocked() && u.isApproved()) m.activeNgos++;
                if (isVerified || (u.isApproved() && !u.isNgoRejected())) m.verifiedNgos++;
            } else if (Constants.ROLE_RECEIVER.equals(role)) {
                m.totalRegisteredReceivers++;
                if (!u.isBlocked()) m.activeReceivers++;
            }
        }

        for (VerificationRequest vr : verifications) {
            if (vr != null && Constants.VERIFICATION_PENDING.equals(vr.getStatus())) {
                m.pendingVerificationRequests++;
            }
        }

        long[] monthBounds = resolveDateBounds(RANGE_MONTH, 0L, 0L, nowMs);
        long[] yearBounds = resolveDateBounds(RANGE_YEAR, 0L, 0L, nowMs);

        Map<String, Integer> categoryCounts = new LinkedHashMap<>();
        Map<String, Integer> monthlyDonationsBuckets = initRecentMonthsBuckets(nowMs, 6);
        Map<String, Integer> monthlyMealsBuckets = initRecentMonthsBuckets(nowMs, 6);

        for (Donation d : donations) {
            if (d == null) continue;
            long created = d.getCreatedAt() != null ? d.getCreatedAt().toDate().getTime() : 0L;
            if (inRange(created, monthBounds[0], monthBounds[1])) m.monthlyDonations++;
            if (inRange(created, yearBounds[0], yearBounds[1])) m.yearlyDonations++;
            addToMonthBucket(monthlyDonationsBuckets, created, 1);

            if (!inRange(created, startMs, endMs)) {
                continue;
            }
            m.totalDonations++;
            String st = d.getStatus();
            String tier = ExpiryClassifier.classify(d, nowMs);
            if (Constants.STATUS_COMPLETED.equals(st)) {
                m.completedDonations++;
                if (d.isUrgent() || d.isUrgentAlertSent() || d.isCriticalAlertSent()) {
                    m.urgentDistributedDonations++;
                }
            } else if (Constants.STATUS_EXPIRED.equals(st) || ExpiryClassifier.TIER_EXPIRED.equals(tier)) {
                m.expiredDonations++;
                if (d.getCompletedQuantity() == 0) {
                    m.expiredUncollectedDonations++;
                }
            } else if (!Constants.STATUS_CANCELLED.equals(st)) {
                m.activeDonations++;
                if (ExpiryClassifier.TIER_CRITICAL.equals(tier)) {
                    m.criticalDonations++;
                } else if (ExpiryClassifier.TIER_URGENT.equals(tier)) {
                    m.urgentDonations++;
                } else if (ExpiryClassifier.TIER_EXPIRING_SOON.equals(tier)) {
                    m.expiringSoonDonations++;
                }
            }
            String cat = d.getEffectiveCategory();
            categoryCounts.put(cat, categoryCounts.getOrDefault(cat, 0) + 1);
        }

        for (FoodRequest r : requests) {
            if (r == null) continue;
            long eventMs = Constants.REQ_STATUS_COMPLETED.equals(r.getStatus()) && r.getCompletedAt() != null
                    ? r.getCompletedAt().toDate().getTime()
                    : (r.getUpdatedAt() != null ? r.getUpdatedAt().toDate().getTime()
                    : (r.getCreatedAt() != null ? r.getCreatedAt().toDate().getTime() : 0L));

            if (Constants.REQ_STATUS_COMPLETED.equals(r.getStatus())) {
                int completedQty = r.getEffectiveCompletedQuantity();
                String unit = r.getUnit() != null ? r.getUnit() : "Meals";
                if (isMealUnit(unit)) {
                    if (inRange(eventMs, monthBounds[0], monthBounds[1])) m.monthlyMealsDistributed += completedQty;
                    if (inRange(eventMs, yearBounds[0], yearBounds[1])) m.yearlyMealsDistributed += completedQty;
                    addToMonthBucket(monthlyMealsBuckets, eventMs, completedQty);
                }
            }

            if (!inRange(eventMs, startMs, endMs)) {
                continue;
            }
            m.totalFoodRequests++;
            String st = r.getStatus();
            if (Constants.REQ_STATUS_COMPLETED.equals(st)) {
                m.completedRequests++;
                int qty = r.getEffectiveCompletedQuantity();
                String unit = r.getUnit() != null ? r.getUnit() : "Meals";
                if (isMealUnit(unit)) {
                    m.totalMealsDistributed += qty;
                }
                m.completedByUnit.put(unit, m.completedByUnit.getOrDefault(unit, 0) + qty);
                m.estimatedFoodWastePreventedKg += estimateWasteKg(qty, unit);

                // Count unique helped UIDs accurately by role (checking user collection first, then requesterRole)
                String reqUid = r.getRequesterId();
                if (reqUid != null && !reqUid.isEmpty()) {
                    User u = userById.get(reqUid);
                    String actualRole = (u != null && u.getRole() != null) ? u.getRole() : r.getRequesterRole();
                    if (Constants.ROLE_RECEIVER.equals(actualRole)) {
                        m.receiversHelpedUids.add(reqUid);
                    } else if (Constants.ROLE_NGO.equals(actualRole)) {
                        m.ngosHelpedUids.add(reqUid);
                    }
                }
            } else if (Constants.REQ_STATUS_PENDING.equals(st)) {
                m.pendingRequests++;
            } else if (Constants.REQ_STATUS_REJECTED.equals(st) || Constants.REQ_STATUS_UNAVAILABLE.equals(st)) {
                m.rejectedRequests++;
            }
        }

        m.receiversHelped = m.receiversHelpedUids.size();
        m.ngosHelped = m.ngosHelpedUids.size();
        m.estimatedFoodWastePreventedKg = round1(m.estimatedFoodWastePreventedKg);

        for (Map.Entry<String, Integer> e : monthlyDonationsBuckets.entrySet()) {
            m.monthlyDonationsChart.add(new BarEntry(e.getKey(), e.getValue()));
        }
        for (Map.Entry<String, Integer> e : monthlyMealsBuckets.entrySet()) {
            m.monthlyMealsChart.add(new BarEntry(e.getKey(), e.getValue()));
        }
        for (Map.Entry<String, Integer> e : categoryCounts.entrySet()) {
            m.categoryChart.add(new BarEntry(e.getKey(), e.getValue()));
        }
        m.rolesChart.add(new BarEntry("Ind. Donors", m.totalIndividualDonors));
        m.rolesChart.add(new BarEntry("Businesses", m.totalBusinessDonors));
        m.rolesChart.add(new BarEntry("NGOs", m.totalRegisteredNgos));
        m.rolesChart.add(new BarEntry("Receivers", m.totalRegisteredReceivers));
        return m;
    }

    public static DonorImpactMetrics computeDonorImpact(User donor,
                                                          @NonNull String donorUid,
                                                          @NonNull List<Donation> allDonations,
                                                          @NonNull List<FoodRequest> donorRequests,
                                                          long startMs,
                                                          long endMs,
                                                          long nowMs) {
        DonorImpactMetrics m = new DonorImpactMetrics();
        m.isBusinessDonor = donor != null && donor.isBusinessDonor();
        m.donorIdentity = donor != null ? donor.getDisplayIdentity() : "Donor";
        m.averageRating = donor != null ? donor.getAverageRating() : 0.0;

        long[] monthBounds = resolveDateBounds(RANGE_MONTH, 0L, 0L, nowMs);
        long[] yearBounds = resolveDateBounds(RANGE_YEAR, 0L, 0L, nowMs);
        Map<String, Integer> monthlyBuckets = initRecentMonthsBuckets(nowMs, 6);

        for (Donation d : allDonations) {
            if (d == null || !donorUid.equals(d.getDonorId())) continue;
            long created = d.getCreatedAt() != null ? d.getCreatedAt().toDate().getTime() : 0L;
            if (inRange(created, monthBounds[0], monthBounds[1])) m.monthlyDonations++;
            if (inRange(created, yearBounds[0], yearBounds[1])) m.yearlyDonations++;
            if (!inRange(created, startMs, endMs)) continue;

            m.totalDonationsPublished++;
            String st = d.getStatus();
            if (Constants.STATUS_COMPLETED.equals(st)) m.completedDonations++;
            else if (Constants.STATUS_EXPIRED.equals(st)) m.expiredDonations++;
            else if (Constants.STATUS_CANCELLED.equals(st)) m.cancelledDonations++;
            else m.activeDonations++;
        }

        Set<String> ngos = new HashSet<>();
        Set<String> receivers = new HashSet<>();

        for (FoodRequest r : donorRequests) {
            if (r == null || !donorUid.equals(r.getDonorId())) continue;
            long eventMs = Constants.REQ_STATUS_COMPLETED.equals(r.getStatus()) && r.getCompletedAt() != null
                    ? r.getCompletedAt().toDate().getTime()
                    : (r.getCreatedAt() != null ? r.getCreatedAt().toDate().getTime() : 0L);

            if (Constants.REQ_STATUS_COMPLETED.equals(r.getStatus())) {
                if (inRange(eventMs, monthBounds[0], monthBounds[1])) m.monthlyCompletedTransactions++;
                if (inRange(eventMs, yearBounds[0], yearBounds[1])) m.yearlyCompletedTransactions++;
                addToMonthBucket(monthlyBuckets, eventMs, r.getEffectiveCompletedQuantity());
            }

            if (!inRange(eventMs, startMs, endMs)) continue;
            String st = r.getStatus();
            if (Constants.REQ_STATUS_PENDING.equals(st)) {
                m.pendingRequests++;
            } else if (Constants.REQ_STATUS_ACCEPTED.equals(st)
                    || Constants.REQ_STATUS_PICKUP_SCHEDULED.equals(st)
                    || Constants.REQ_STATUS_PICKED_UP.equals(st)
                    || Constants.REQ_STATUS_HANDED_OVER.equals(st)
                    || Constants.REQ_STATUS_AWAITING_CONFIRMATION.equals(st)) {
                m.acceptedRequests++;
            } else if (Constants.REQ_STATUS_COMPLETED.equals(st)) {
                m.completedPickups++;
                int qty = r.getEffectiveCompletedQuantity();
                String unit = r.getUnit() != null ? r.getUnit() : "Meals";
                if (isMealUnit(unit)) m.completedMealsDistributed += qty;
                m.completedByUnit.put(unit, m.completedByUnit.getOrDefault(unit, 0) + qty);
                m.estimatedWastePreventedKg += estimateWasteKg(qty, unit);
                m.recentCompletedTransactions.add(r);
                if (r.getRequesterId() != null) {
                    if (Constants.ROLE_NGO.equals(r.getRequesterRole())) ngos.add(r.getRequesterId());
                    else if (Constants.ROLE_RECEIVER.equals(r.getRequesterRole())) receivers.add(r.getRequesterId());
                }
            }
        }

        m.ngosHelped = ngos.size();
        m.receiversHelped = receivers.size();
        m.estimatedWastePreventedKg = round1(m.estimatedWastePreventedKg);
        for (Map.Entry<String, Integer> e : monthlyBuckets.entrySet()) {
            m.monthlyChart.add(new BarEntry(e.getKey(), e.getValue()));
        }
        return m;
    }

    public static NgoImpactMetrics computeNgoImpact(@NonNull String ngoUid,
                                                      @NonNull List<FoodRequest> myRequests,
                                                      @NonNull Map<String, User> userById,
                                                      long startMs,
                                                      long endMs,
                                                      long nowMs) {
        NgoImpactMetrics m = new NgoImpactMetrics();
        long[] monthBounds = resolveDateBounds(RANGE_MONTH, 0L, 0L, nowMs);
        long[] yearBounds = resolveDateBounds(RANGE_YEAR, 0L, 0L, nowMs);
        Map<String, Integer> monthlyBuckets = initRecentMonthsBuckets(nowMs, 6);

        Set<String> donorUids = new HashSet<>();
        Set<String> businessDonorUids = new HashSet<>();
        Map<String, ContributorAccum> donorAccum = new HashMap<>();

        for (FoodRequest r : myRequests) {
            if (r == null || !ngoUid.equals(r.getRequesterId())) continue;
            long eventMs = Constants.REQ_STATUS_COMPLETED.equals(r.getStatus()) && r.getCompletedAt() != null
                    ? r.getCompletedAt().toDate().getTime()
                    : (r.getCreatedAt() != null ? r.getCreatedAt().toDate().getTime() : 0L);

            if (Constants.REQ_STATUS_COMPLETED.equals(r.getStatus())) {
                int qty = r.getEffectiveCompletedQuantity();
                String unit = r.getUnit() != null ? r.getUnit() : "Meals";
                if (inRange(eventMs, monthBounds[0], monthBounds[1])) {
                    m.monthlyPickups++;
                    if (isMealUnit(unit)) m.monthlyMealsReceived += qty;
                }
                if (inRange(eventMs, yearBounds[0], yearBounds[1])) {
                    m.yearlyPickups++;
                    if (isMealUnit(unit)) m.yearlyMealsReceived += qty;
                }
                addToMonthBucket(monthlyBuckets, eventMs, qty);
            }

            if (!inRange(eventMs, startMs, endMs)) continue;
            m.totalRequests++;
            String st = r.getStatus();
            if (Constants.REQ_STATUS_PENDING.equals(st)) {
                m.pendingRequests++;
            } else if (Constants.REQ_STATUS_REJECTED.equals(st) || Constants.REQ_STATUS_UNAVAILABLE.equals(st)) {
                m.rejectedRequests++;
            } else if (Constants.REQ_STATUS_CANCELLED.equals(st)) {
                m.cancelledRequests++;
            } else if (Constants.REQ_STATUS_COMPLETED.equals(st)) {
                m.completedPickups++;
                int qty = r.getEffectiveCompletedQuantity();
                String unit = r.getUnit() != null ? r.getUnit() : "Meals";
                if (isMealUnit(unit)) m.totalMealsReceived += qty;
                m.receivedByUnit.put(unit, m.receivedByUnit.getOrDefault(unit, 0) + qty);
                m.recentCompletedPickups.add(r);

                String donorId = r.getDonorId();
                if (donorId != null && !donorId.isEmpty()) {
                    donorUids.add(donorId);
                    User donorUser = userById.get(donorId);
                    boolean isBiz = (donorUser != null && donorUser.isBusinessDonor())
                            || "Business Donor".equalsIgnoreCase(r.getDonorRole());
                    if (isBiz) businessDonorUids.add(donorId);

                    ContributorAccum acc = donorAccum.get(donorId);
                    if (acc == null) {
                        acc = new ContributorAccum(donorId,
                                donorUser != null ? donorUser.getDisplayIdentity() : r.getDonorName(),
                                Constants.formatRoleDisplay(Constants.ROLE_DONOR,
                                        donorUser != null ? donorUser.getDonorType() : r.getDonorRole()),
                                donorUser != null ? donorUser.getVerificationBadge() : "",
                                donorUser != null ? donorUser.getAverageRating() : 0.0);
                        donorAccum.put(donorId, acc);
                    }
                    acc.add(qty, unit, r.getDonationTitle(), eventMs);
                }
            } else {
                m.acceptedRequests++;
            }
        }

        m.donorsSupportedBy = donorUids.size();
        m.businessDonorsSupportedBy = businessDonorUids.size();
        for (ContributorAccum acc : donorAccum.values()) {
            m.donorContributions.add(acc.build());
        }
        Collections.sort(m.donorContributions, (a, b) -> Integer.compare(b.totalUnitsCompleted, a.totalUnitsCompleted));
        for (Map.Entry<String, Integer> e : monthlyBuckets.entrySet()) {
            m.monthlyChart.add(new BarEntry(e.getKey(), e.getValue()));
        }
        return m;
    }

    public static ReceiverImpactMetrics computeReceiverImpact(@NonNull String receiverUid,
                                                                @NonNull List<FoodRequest> myRequests,
                                                                @NonNull Map<String, User> userById,
                                                                long startMs,
                                                                long endMs,
                                                                long nowMs) {
        // Reuses identical transaction-backed logic while projecting receiver-specific metrics cleanly
        NgoImpactMetrics base = computeNgoImpact(receiverUid, myRequests, userById, startMs, endMs, nowMs);
        ReceiverImpactMetrics m = new ReceiverImpactMetrics();
        m.totalRequests = base.totalRequests;
        m.acceptedRequests = base.acceptedRequests;
        m.completedRequests = base.completedPickups;
        m.pendingRequests = base.pendingRequests;
        m.rejectedRequests = base.rejectedRequests;
        m.cancelledRequests = base.cancelledRequests;
        m.totalMealsReceived = base.totalMealsReceived;
        m.receivedByUnit.putAll(base.receivedByUnit);
        m.donorsWhoHelped = base.donorsSupportedBy;
        m.monthlyCompleted = base.monthlyPickups;
        m.yearlyCompleted = base.yearlyPickups;
        m.monthlyMealsReceived = base.monthlyMealsReceived;
        m.yearlyMealsReceived = base.yearlyMealsReceived;
        m.donorHistory.addAll(base.donorContributions);
        m.recentCompleted.addAll(base.recentCompletedPickups);
        m.monthlyChart.addAll(base.monthlyChart);
        return m;
    }

    private static class ContributorAccum {
        final String donorId;
        final String donorName;
        final String donorTypeLabel;
        final String verifiedBadge;
        final double donorRating;
        int txCount = 0;
        int totalQty = 0;
        final Map<String, Integer> byUnit = new LinkedHashMap<>();
        String lastFood = "";
        long lastMs = 0L;

        ContributorAccum(String donorId, String donorName, String donorTypeLabel, String verifiedBadge, double donorRating) {
            this.donorId = donorId;
            this.donorName = donorName != null ? donorName : "Donor";
            this.donorTypeLabel = donorTypeLabel;
            this.verifiedBadge = verifiedBadge != null ? verifiedBadge : "";
            this.donorRating = donorRating;
        }

        void add(int qty, String unit, String foodTitle, long ms) {
            txCount++;
            totalQty += qty;
            byUnit.put(unit, byUnit.getOrDefault(unit, 0) + qty);
            if (ms >= lastMs) {
                lastMs = ms;
                if (foodTitle != null && !foodTitle.isEmpty()) lastFood = foodTitle;
            }
        }

        DonorContributionRow build() {
            return new DonorContributionRow(
                    donorId, donorName, donorTypeLabel, verifiedBadge, donorRating,
                    txCount, totalQty, byUnit, lastFood, lastMs
            );
        }
    }

    public static boolean isMealUnit(String unit) {
        return "Meals".equalsIgnoreCase(unit)
                || "Plates".equalsIgnoreCase(unit)
                || "Dishes".equalsIgnoreCase(unit);
    }

    public static double estimateWasteKg(int qty, String unit) {
        if (qty <= 0 || unit == null) return 0.0;
        String u = unit.trim().toLowerCase(Locale.US);
        if (u.equals("kilograms") || u.equals("kg")) return qty;
        if (u.equals("grams") || u.equals("g")) return qty / 1000.0;
        if (u.equals("meals") || u.equals("plates") || u.equals("dishes")) return qty * KG_PER_MEAL_OR_PLATE;
        if (u.equals("packets") || u.equals("boxes")) return qty * KG_PER_PACKET_OR_BOX;
        if (u.equals("pieces")) return qty * KG_PER_PIECE;
        return qty * KG_PER_MEAL_OR_PLATE;
    }

    private static boolean inRange(long ts, long start, long end) {
        if (start == 0L && end == Long.MAX_VALUE) return true;
        return ts >= start && ts <= end;
    }

    private static void zeroTimeOfDay(Calendar cal) {
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
    }

    private static Map<String, Integer> initRecentMonthsBuckets(long nowMs, int count) {
        Map<String, Integer> map = new LinkedHashMap<>();
        SimpleDateFormat fmt = new SimpleDateFormat("MMM", Locale.US);
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMs);
        cal.add(Calendar.MONTH, -(count - 1));
        for (int i = 0; i < count; i++) {
            map.put(fmt.format(cal.getTime()), 0);
            cal.add(Calendar.MONTH, 1);
        }
        return map;
    }

    private static void addToMonthBucket(Map<String, Integer> buckets, long ts, int delta) {
        if (ts <= 0) return;
        SimpleDateFormat fmt = new SimpleDateFormat("MMM", Locale.US);
        String key = fmt.format(new Date(ts));
        if (buckets.containsKey(key)) {
            buckets.put(key, buckets.get(key) + delta);
        }
    }

    private static double round1(double val) {
        return Math.round(val * 10.0) / 10.0;
    }
}
