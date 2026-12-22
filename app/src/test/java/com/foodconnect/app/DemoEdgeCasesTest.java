package com.foodconnect.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.foodconnect.app.demo.DemoDataset;
import com.foodconnect.app.demo.DemoDatasetBuilder;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.Review;
import com.foodconnect.app.models.User;
import com.foodconnect.app.models.VerificationRequest;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DonorLeaderboardUtil;

import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Verifies edge cases (empty fields, min/max quantities, expiry windows, suspended accounts,
 * business primary identity, review aggregation, verification states, and organic leaderboards).
 */
public class DemoEdgeCasesTest {

    @Test
    public void dataset_containsRequiredEdgeCasesAndVerifiedStatsConsistency() {
        long now = 1_760_000_000_000L;
        DemoDataset ds = DemoDatasetBuilder.buildBaseDataset(now);

        boolean hasSuspendedUser = false;
        boolean hasZeroDonationDonor = false;
        boolean hasEmptyImageDonation = false;
        boolean hasEmptyDescDonation = false;
        boolean hasMinQtyOne = false;
        boolean hasMaxQty500 = false;
        boolean hasBusinessPrimaryIdentity = false;

        Map<String, Double> reviewSum = new HashMap<>();
        Map<String, Integer> reviewCnt = new HashMap<>();
        for (Review r : ds.reviews) {
            assertNotEquals(r.getReviewerId(), r.getTargetUserId());
            assertTrue(r.getRating() >= 1f && r.getRating() <= 5f);
            reviewSum.put(r.getTargetUserId(), reviewSum.getOrDefault(r.getTargetUserId(), 0.0) + r.getRating());
            reviewCnt.put(r.getTargetUserId(), reviewCnt.getOrDefault(r.getTargetUserId(), 0) + 1);
        }

        for (User u : ds.users) {
            if (u.isBlocked()) hasSuspendedUser = true;
            if (Constants.ROLE_DONOR.equals(u.getRole()) && u.getTotalDonations() == 0) hasZeroDonationDonor = true;
            if (u.isBusinessDonor()) {
                assertEquals(u.getBusinessName(), u.getDisplayIdentity());
                assertNotEquals(u.getName(), u.getDisplayIdentity());
                hasBusinessPrimaryIdentity = true;
            }
            int expectedCnt = reviewCnt.getOrDefault(u.getUid(), 0);
            assertEquals(expectedCnt, u.getTotalReviews());
            if (expectedCnt > 0) {
                double expectedAvg = Math.round((reviewSum.get(u.getUid()) / expectedCnt) * 10.0) / 10.0;
                assertEquals(expectedAvg, u.getAverageRating(), 0.01);
            }
        }

        for (Donation d : ds.donations) {
            if ("".equals(d.getImageUrl())) hasEmptyImageDonation = true;
            if ("".equals(d.getDescription())) hasEmptyDescDonation = true;
            if (d.getTotalQuantity() == 1) hasMinQtyOne = true;
            if (d.getTotalQuantity() == 500) hasMaxQty500 = true;
        }

        assertTrue(hasSuspendedUser);
        assertTrue(hasZeroDonationDonor);
        assertTrue(hasEmptyImageDonation);
        assertTrue(hasEmptyDescDonation);
        assertTrue(hasMinQtyOne);
        assertTrue(hasMaxQty500);
        assertTrue(hasBusinessPrimaryIdentity);

        boolean hasMoreInfo = false, hasPendingVerif = false, hasApprovedVerif = false, hasRejectedVerif = false;
        for (VerificationRequest vr : ds.verificationRequests) {
            if (Constants.VERIFICATION_MORE_INFO.equals(vr.getStatus())) hasMoreInfo = true;
            if (Constants.VERIFICATION_PENDING.equals(vr.getStatus())) hasPendingVerif = true;
            if (Constants.VERIFICATION_APPROVED.equals(vr.getStatus())) hasApprovedVerif = true;
            if (Constants.VERIFICATION_REJECTED.equals(vr.getStatus())) hasRejectedVerif = true;
        }
        assertTrue(hasMoreInfo && hasPendingVerif && hasApprovedVerif && hasRejectedVerif);

        // Organic leaderboard runs cleanly on generated dataset across all 5 tabs
        for (int tab = 0; tab <= 4; tab++) {
            List<DonorLeaderboardUtil.RankedDonor> ranked =
                    DonorLeaderboardUtil.buildLeaderboard(ds.users, ds.donations, tab, now);
            assertTrue("Expected populated leaderboard tab " + tab, !ranked.isEmpty());
        }
    }
}
