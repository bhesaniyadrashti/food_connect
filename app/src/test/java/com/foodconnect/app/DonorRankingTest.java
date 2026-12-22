package com.foodconnect.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DonorLeaderboardUtil;
import com.google.firebase.Timestamp;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * Unit tests for organic Featured Donors & Leaderboards ranking logic.
 */
public class DonorRankingTest {

    private User makeDonor(String uid, String name, String donorType, String bizName,
                           int completed, int qty, double rating, int reviews,
                           boolean featured, boolean blocked) {
        User u = new User(uid, name, uid + "@test.com", "9876543210",
                Constants.ROLE_DONOR, true, blocked, Timestamp.now());
        u.setDonorType(donorType);
        u.setBusinessName(bizName);
        u.setCompletedDonations(completed);
        u.setTotalDonations(completed + 1);
        u.setTotalQuantityDonated(qty);
        u.setAverageRating(rating);
        u.setTotalReviews(reviews);
        u.setFeatured(featured);
        return u;
    }

    @Test
    public void topDonors_excludesBlockedAndRanksHighestScoreFirst() {
        User royal = makeDonor("u1", "Owner", Constants.DONOR_TYPE_BUSINESS, "Royal Restaurant",
                12, 300, 4.9, 15, true, false);
        User rahul = makeDonor("u2", "Rahul Patel", Constants.DONOR_TYPE_INDIVIDUAL, "",
                4, 50, 4.5, 4, false, false);
        User blocked = makeDonor("u3", "Spammer", Constants.DONOR_TYPE_INDIVIDUAL, "",
                99, 9999, 5.0, 50, true, true);

        List<DonorLeaderboardUtil.RankedDonor> top = DonorLeaderboardUtil.buildLeaderboard(
                Arrays.asList(rahul, blocked, royal),
                Collections.emptyList(),
                DonorLeaderboardUtil.TAB_TOP_DONORS,
                System.currentTimeMillis()
        );

        assertEquals(2, top.size());
        assertEquals("u1", top.get(0).user.getUid());
        assertEquals("u2", top.get(1).user.getUid());
    }

    @Test
    public void activeRestaurants_filtersOutIndividualDonors() {
        User royal = makeDonor("u1", "Owner", Constants.DONOR_TYPE_BUSINESS, "Royal Restaurant",
                8, 200, 4.7, 10, false, false);
        User rahul = makeDonor("u2", "Rahul Patel", Constants.DONOR_TYPE_INDIVIDUAL, "",
                15, 400, 4.9, 20, true, false);

        List<DonorLeaderboardUtil.RankedDonor> restaurants = DonorLeaderboardUtil.buildLeaderboard(
                Arrays.asList(rahul, royal),
                Collections.emptyList(),
                DonorLeaderboardUtil.TAB_ACTIVE_RESTAURANTS,
                System.currentTimeMillis()
        );

        assertEquals(1, restaurants.size());
        assertEquals("Royal Restaurant", restaurants.get(0).user.getDisplayIdentity());
    }

    @Test
    public void monthlyChampions_aggregatesCompletedDonationsInCurrentMonth() {
        User d1 = makeDonor("u1", "Asha", Constants.DONOR_TYPE_INDIVIDUAL, "",
                5, 100, 4.6, 5, false, false);
        User d2 = makeDonor("u2", "Taj Hotel", Constants.DONOR_TYPE_BUSINESS, "Taj Hotel",
                5, 100, 4.8, 5, false, false);

        long now = System.currentTimeMillis();
        Donation recent = new Donation();
        recent.setDonorId("u2");
        recent.setTotalQuantity(60);
        recent.setStatus(Constants.STATUS_COMPLETED);
        recent.setUpdatedAt(new Timestamp(new Date(now - 60_000L)));

        Donation old = new Donation();
        old.setDonorId("u1");
        old.setTotalQuantity(200);
        old.setStatus(Constants.STATUS_COMPLETED);
        old.setUpdatedAt(new Timestamp(new Date(now - 90L * 24 * 60 * 60 * 1000L)));

        List<DonorLeaderboardUtil.RankedDonor> champs = DonorLeaderboardUtil.buildLeaderboard(
                Arrays.asList(d1, d2),
                Arrays.asList(recent, old),
                DonorLeaderboardUtil.TAB_MONTHLY_CHAMPIONS,
                now
        );

        assertFalse(champs.isEmpty());
        assertEquals(1, champs.size());
        assertEquals("u2", champs.get(0).user.getUid());
        assertEquals(60, champs.get(0).displayQuantity);
    }
}
