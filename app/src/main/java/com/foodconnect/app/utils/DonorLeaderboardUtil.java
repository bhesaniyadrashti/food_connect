package com.foodconnect.app.utils;

import androidx.annotation.NonNull;

import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.User;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure organic donor ranking & leaderboard utility (Phase 4).
 * Ranks Donors solely on real activity, quantity donated, completed donations, ratings,
 * verification status, and organic admin-granted featured status (no paid promotions).
 */
public final class DonorLeaderboardUtil {

    public static final int TAB_FEATURED = 0;
    public static final int TAB_TOP_DONORS = 1;
    public static final int TAB_ACTIVE_RESTAURANTS = 2;
    public static final int TAB_HIGHEST_RATED = 3;
    public static final int TAB_MONTHLY_CHAMPIONS = 4;

    private DonorLeaderboardUtil() {
    }

    public static class RankedDonor {
        public final User user;
        public final int displayCompletedCount;
        public final int displayQuantity;
        public final double score;

        public RankedDonor(User user, int displayCompletedCount, int displayQuantity, double score) {
            this.user = user;
            this.displayCompletedCount = displayCompletedCount;
            this.displayQuantity = displayQuantity;
            this.score = score;
        }
    }

    public static List<RankedDonor> buildLeaderboard(@NonNull List<User> allUsers,
                                                     @NonNull List<Donation> allDonations,
                                                     int tabIndex,
                                                     long nowMs) {
        List<User> eligibleDonors = new ArrayList<>();
        for (User u : allUsers) {
            if (u != null && Constants.ROLE_DONOR.equals(u.getRole()) && !u.isBlocked()) {
                eligibleDonors.add(u);
            }
        }

        if (tabIndex == TAB_MONTHLY_CHAMPIONS) {
            return buildMonthlyChampions(eligibleDonors, allDonations, nowMs);
        }

        List<RankedDonor> result = new ArrayList<>();
        for (User donor : eligibleDonors) {
            if (tabIndex == TAB_FEATURED) {
                boolean qualifiesOrganic = donor.isFeatured()
                        || (donor.getCompletedDonations() >= 2 && donor.getAverageRating() >= 4.0)
                        || (donor.getVerificationBadge() != null && !donor.getVerificationBadge().isEmpty()
                        && donor.getCompletedDonations() >= 1);
                if (!qualifiesOrganic) {
                    continue;
                }
                double score = computeOrganicScore(donor) + (donor.isFeatured() ? 1000.0 : 0.0);
                result.add(new RankedDonor(donor, donor.getCompletedDonations(), donor.getTotalQuantityDonated(), score));
            } else if (tabIndex == TAB_TOP_DONORS) {
                double score = computeOrganicScore(donor);
                if (score > 0 || donor.getTotalDonations() > 0) {
                    result.add(new RankedDonor(donor, donor.getCompletedDonations(), donor.getTotalQuantityDonated(), score));
                }
            } else if (tabIndex == TAB_ACTIVE_RESTAURANTS) {
                if (!donor.isBusinessDonor()) {
                    continue;
                }
                double score = donor.getCompletedDonations() * 30.0
                        + donor.getTotalQuantityDonated() * 2.0
                        + donor.getTotalDonations() * 10.0
                        + donor.getAverageRating() * 10.0;
                result.add(new RankedDonor(donor, donor.getCompletedDonations(), donor.getTotalQuantityDonated(), score));
            } else if (tabIndex == TAB_HIGHEST_RATED) {
                if (donor.getTotalReviews() <= 0) {
                    continue;
                }
                double score = donor.getAverageRating() * 100.0 + Math.min(donor.getTotalReviews(), 50);
                result.add(new RankedDonor(donor, donor.getCompletedDonations(), donor.getTotalQuantityDonated(), score));
            }
        }

        Collections.sort(result, (a, b) -> {
            int cmp = Double.compare(b.score, a.score);
            if (cmp != 0) return cmp;
            cmp = Integer.compare(b.displayQuantity, a.displayQuantity);
            if (cmp != 0) return cmp;
            return Double.compare(b.user.getAverageRating(), a.user.getAverageRating());
        });
        return result;
    }

    private static List<RankedDonor> buildMonthlyChampions(List<User> donors,
                                                           List<Donation> donations,
                                                           long nowMs) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMs);
        int currentYear = cal.get(Calendar.YEAR);
        int currentMonth = cal.get(Calendar.MONTH);

        Map<String, Integer> monthCompletedCount = new HashMap<>();
        Map<String, Integer> monthQuantity = new HashMap<>();

        for (Donation d : donations) {
            if (d == null || d.getDonorId() == null || !Constants.STATUS_COMPLETED.equals(d.getStatus())) {
                continue;
            }
            long ts = d.getUpdatedAt() != null
                    ? d.getUpdatedAt().toDate().getTime()
                    : (d.getCreatedAt() != null ? d.getCreatedAt().toDate().getTime() : 0L);
            if (ts <= 0) {
                continue;
            }
            cal.setTimeInMillis(ts);
            if (cal.get(Calendar.YEAR) == currentYear && cal.get(Calendar.MONTH) == currentMonth) {
                String uid = d.getDonorId();
                monthCompletedCount.put(uid, monthCompletedCount.getOrDefault(uid, 0) + 1);
                monthQuantity.put(uid, monthQuantity.getOrDefault(uid, 0) + d.getEffectiveTotalQuantity());
            }
        }

        List<RankedDonor> result = new ArrayList<>();
        for (User donor : donors) {
            int count = monthCompletedCount.getOrDefault(donor.getUid(), 0);
            int qty = monthQuantity.getOrDefault(donor.getUid(), 0);
            if (count > 0 || qty > 0) {
                double score = qty * 2.0 + count * 25.0 + donor.getAverageRating() * 10.0;
                result.add(new RankedDonor(donor, count, qty, score));
            }
        }

        Collections.sort(result, (a, b) -> {
            int cmp = Double.compare(b.score, a.score);
            if (cmp != 0) return cmp;
            return Integer.compare(b.displayQuantity, a.displayQuantity);
        });
        return result;
    }

    public static double computeOrganicScore(@NonNull User donor) {
        boolean isVerified = donor.getVerificationBadge() != null && !donor.getVerificationBadge().isEmpty();
        return donor.getTotalQuantityDonated() * 2.0
                + donor.getCompletedDonations() * 25.0
                + donor.getTotalDonations() * 5.0
                + donor.getAverageRating() * 15.0
                + (isVerified ? 30.0 : 0.0);
    }
}
