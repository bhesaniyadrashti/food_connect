package com.foodconnect.app;

import com.foodconnect.app.models.AppNotification;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.User;
import com.foodconnect.app.repositories.UrgentExpiryCoordinator;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.ExpiryClassifier;
import com.foodconnect.app.utils.ImpactCalculator;
import com.foodconnect.app.viewmodels.NgoViewModel;
import com.google.firebase.Timestamp;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * Covers all 14 Urgent Food, Expiring Soon, List/Map Unified Filtering,
 * Deduplicated Notification Keys, Notification Category Filtering, and Admin Monitoring scenarios.
 */
public class UrgentExpirySystemTest {

    private static final long FIXED_NOW_MS = 1_760_000_000_000L;

    @Test
    public void scenario1to5_expiryClassificationTiersWithControlledTimestamps() {
        Donation normal = makeDonation("d_norm", "Vegetable Pulao", "Ahmedabad",
                Constants.FOOD_TYPE_VEG, 20, FIXED_NOW_MS + TimeUnit.HOURS.toMillis(30), false);
        Donation expiringSoon = makeDonation("d_soon", "Gujarati Thali", "Surat",
                Constants.FOOD_TYPE_VEG, 15, FIXED_NOW_MS + TimeUnit.HOURS.toMillis(18), false);
        Donation urgentByWindow = makeDonation("d_urg", "Roti Sabzi", "Ahmedabad",
                Constants.FOOD_TYPE_VEG, 10, FIXED_NOW_MS + TimeUnit.HOURS.toMillis(5), false);
        Donation urgentByFlag = makeDonation("d_flag", "Party Packs", "Vadodara",
                Constants.FOOD_TYPE_NON_VEG, 12, FIXED_NOW_MS + TimeUnit.HOURS.toMillis(36), true);
        Donation critical = makeDonation("d_crit", "Warm Khichdi", "Ahmedabad",
                Constants.FOOD_TYPE_VEG, 8, FIXED_NOW_MS + TimeUnit.HOURS.toMillis(1), false);
        Donation expired = makeDonation("d_exp", "Stale Bread", "Ahmedabad",
                Constants.FOOD_TYPE_VEG, 5, FIXED_NOW_MS - TimeUnit.MINUTES.toMillis(10), false);

        assertEquals(ExpiryClassifier.TIER_NORMAL, ExpiryClassifier.classify(normal, FIXED_NOW_MS));
        assertEquals(ExpiryClassifier.TIER_EXPIRING_SOON, ExpiryClassifier.classify(expiringSoon, FIXED_NOW_MS));
        assertEquals(ExpiryClassifier.TIER_URGENT, ExpiryClassifier.classify(urgentByWindow, FIXED_NOW_MS));
        assertEquals(ExpiryClassifier.TIER_URGENT, ExpiryClassifier.classify(urgentByFlag, FIXED_NOW_MS));
        assertEquals(ExpiryClassifier.TIER_CRITICAL, ExpiryClassifier.classify(critical, FIXED_NOW_MS));
        assertEquals(ExpiryClassifier.TIER_EXPIRED, ExpiryClassifier.classify(expired, FIXED_NOW_MS));

        assertTrue(ExpiryClassifier.isEligibleActive(normal, FIXED_NOW_MS));
        assertTrue(ExpiryClassifier.isEligibleActive(critical, FIXED_NOW_MS));
        assertFalse(ExpiryClassifier.isEligibleActive(expired, FIXED_NOW_MS));
    }

    @Test
    public void scenario5_9_10_11_listAndMapFiltersConsistentAcrossCityAndExpiryTiers() {
        List<Donation> pool = Arrays.asList(
                makeDonation("d_ahm_norm", "Dal Rice", "Ahmedabad", Constants.FOOD_TYPE_VEG, 10, FIXED_NOW_MS + TimeUnit.HOURS.toMillis(30), false),
                makeDonation("d_ahm_urg", "Gujarati Thali", "Ahmedabad", Constants.FOOD_TYPE_VEG, 10, FIXED_NOW_MS + TimeUnit.HOURS.toMillis(5), false),
                makeDonation("d_ahm_crit", "Idli Sambar", "Ahmedabad", Constants.FOOD_TYPE_VEG, 8, FIXED_NOW_MS + TimeUnit.HOURS.toMillis(1), false),
                makeDonation("d_sur_soon", "Surti Undhiyu", "Surat", Constants.FOOD_TYPE_VEG, 12, FIXED_NOW_MS + TimeUnit.HOURS.toMillis(18), false),
                makeDonation("d_vad_crit", "Vadodara Biryani", "Vadodara", Constants.FOOD_TYPE_NON_VEG, 15, FIXED_NOW_MS + TimeUnit.HOURS.toMillis(2), false),
                makeDonation("d_ahm_exp", "Expired Snacks", "Ahmedabad", Constants.FOOD_TYPE_VEG, 10, FIXED_NOW_MS - TimeUnit.HOURS.toMillis(2), false)
        );

        // Scenario 5 & 11: Default All Available excludes expired food
        NgoViewModel.FilterCriteria allActive = new NgoViewModel.FilterCriteria(
                0, "", "", 0, 0, false, false, false, NgoViewModel.SORT_NEAREST, "", "");
        List<Donation> activeList = NgoViewModel.filterAndSort(pool, allActive, "", 0.0, 0.0, FIXED_NOW_MS);
        assertEquals(5, activeList.size());
        for (Donation d : activeList) {
            assertNotEquals("d_ahm_exp", d.getId());
        }

        // Normal Food filter (>24h remaining)
        NgoViewModel.FilterCriteria ahmNormal = new NgoViewModel.FilterCriteria(
                0, "", "", 0, 0, false, false, false, NgoViewModel.SORT_EARLIEST_EXPIRY,
                "Ahmedabad", ExpiryClassifier.TIER_NORMAL);
        List<Donation> ahmNormalList = NgoViewModel.filterAndSort(pool, ahmNormal, "", 0.0, 0.0, FIXED_NOW_MS);
        assertEquals(1, ahmNormalList.size());
        assertEquals("d_ahm_norm", ahmNormalList.get(0).getId());

        // Vadodara + Non-Veg + Critical (<3h)
        NgoViewModel.FilterCriteria vadCritical = new NgoViewModel.FilterCriteria(
                0, Constants.FOOD_TYPE_NON_VEG, "", 0, 0, false, false, false, NgoViewModel.SORT_NEAREST,
                "Vadodara", ExpiryClassifier.TIER_CRITICAL);
        List<Donation> vadCritList = NgoViewModel.filterAndSort(pool, vadCritical, "", 0.0, 0.0, FIXED_NOW_MS);
        assertEquals(1, vadCritList.size());
        assertEquals("d_vad_crit", vadCritList.get(0).getId());

        // Surat + Expiring Soon (12-24h)
        NgoViewModel.FilterCriteria suratSoon = new NgoViewModel.FilterCriteria(
                0, "", "", 0, 0, false, false, false, NgoViewModel.SORT_NEAREST,
                "Surat", ExpiryClassifier.TIER_EXPIRING_SOON);
        List<Donation> suratSoonList = NgoViewModel.filterAndSort(pool, suratSoon, "", 0.0, 0.0, FIXED_NOW_MS);
        assertEquals(1, suratSoonList.size());
        assertEquals("d_sur_soon", suratSoonList.get(0).getId());

        // Explicit Expired History filter surfaces ONLY expired food
        NgoViewModel.FilterCriteria expiredOnly = new NgoViewModel.FilterCriteria(
                0, "", "", 0, 0, false, false, false, NgoViewModel.SORT_NEAREST,
                "", ExpiryClassifier.TIER_EXPIRED);
        List<Donation> expiredList = NgoViewModel.filterAndSort(pool, expiredOnly, "", 0.0, 0.0, FIXED_NOW_MS);
        assertEquals(1, expiredList.size());
        assertEquals("d_ahm_exp", expiredList.get(0).getId());
    }

    @Test
    public void scenario6to8_12_eligibleNotificationTargetingAndNoDuplicateKeys() {
        Donation d = makeDonation("don_ahm_1", "Hot Khichdi", "Ahmedabad",
                Constants.FOOD_TYPE_VEG, 25, FIXED_NOW_MS + TimeUnit.HOURS.toMillis(2), true);
        d.setDonorId("donor_owner_1");
        d.setLatitude(23.0365);
        d.setLongitude(72.5611);

        User approvedNgoAhm = makeUser("ngo_ahm", Constants.ROLE_NGO, true, false, "Ahmedabad", 23.0225, 72.5714);
        User pendingNgoAhm = makeUser("ngo_pend", Constants.ROLE_NGO, false, false, "Ahmedabad", 23.0225, 72.5714);
        User receiverAhm = makeUser("rec_ahm", Constants.ROLE_RECEIVER, true, false, "Ahmedabad", 22.9962, 72.6033);
        User blockedRec = makeUser("rec_blk", Constants.ROLE_RECEIVER, true, true, "Ahmedabad", 23.0365, 72.5611);
        User distantRecMumbai = makeUser("rec_mum", Constants.ROLE_RECEIVER, true, false, "Mumbai", 19.0760, 72.8777);
        User selfDonor = makeUser("donor_owner_1", Constants.ROLE_DONOR, true, false, "Ahmedabad", 23.0365, 72.5611);

        assertTrue(UrgentExpiryCoordinator.isUserEligibleForDonationAlert(approvedNgoAhm, d));
        assertTrue(UrgentExpiryCoordinator.isUserEligibleForDonationAlert(receiverAhm, d));
        assertFalse(UrgentExpiryCoordinator.isUserEligibleForDonationAlert(pendingNgoAhm, d));
        assertFalse(UrgentExpiryCoordinator.isUserEligibleForDonationAlert(blockedRec, d));
        assertFalse(UrgentExpiryCoordinator.isUserEligibleForDonationAlert(distantRecMumbai, d));
        assertFalse(UrgentExpiryCoordinator.isUserEligibleForDonationAlert(selfDonor, d));

        // Repeated runs produce identical deterministic document IDs -> zero duplicate writes
        String k1 = ExpiryClassifier.buildDeterministicEventKey("crit", d.getId(), receiverAhm.getUid());
        String k2 = ExpiryClassifier.buildDeterministicEventKey("crit", d.getId(), receiverAhm.getUid());
        assertEquals(k1, k2);
    }

    @Test
    public void notificationCategoryFiltering_coversAll8Categories() {
        List<AppNotification> all = Arrays.asList(
                makeNotif("1", Constants.NOTIF_TYPE_URGENT_EXPIRY, "New Urgent Food Available"),
                makeNotif("2", Constants.NOTIF_TYPE_EXPIRY_SOON, "Food Expiring Soon"),
                makeNotif("3", Constants.NOTIF_TYPE_CRITICAL_EXPIRY, "Critical Expiry Alert!"),
                makeNotif("4", Constants.NOTIF_TYPE_FOOD_EXPIRED, "Food Already Expired"),
                makeNotif("5", Constants.NOTIF_TYPE_FOOD_REQUEST, "Urgent Food Request Received"),
                makeNotif("6", Constants.NOTIF_TYPE_REQUEST_ACCEPTED, "Food Request Accepted!"),
                makeNotif("7", Constants.NOTIF_TYPE_DONATION_STATUS, "Food Handed Over"),
                makeNotif("8", Constants.NOTIF_TYPE_DONATION_STATUS, "Urgent Donation Completed!"),
                makeNotif("9", Constants.NOTIF_TYPE_ADMIN_BROADCAST, "Admin Platform Alert")
        );

        assertEquals(9, ExpiryClassifier.filterNotificationsByCategory(all, ExpiryClassifier.NOTIF_CAT_ALL).size());
        assertEquals(2, ExpiryClassifier.filterNotificationsByCategory(all, ExpiryClassifier.NOTIF_CAT_URGENT).size());
        assertEquals(3, ExpiryClassifier.filterNotificationsByCategory(all, ExpiryClassifier.NOTIF_CAT_EXPIRING_SOON).size());
        assertEquals(1, ExpiryClassifier.filterNotificationsByCategory(all, ExpiryClassifier.NOTIF_CAT_REQUESTS).size());
        assertEquals(1, ExpiryClassifier.filterNotificationsByCategory(all, ExpiryClassifier.NOTIF_CAT_ACCEPTED_REJECTED).size());
        assertEquals(1, ExpiryClassifier.filterNotificationsByCategory(all, ExpiryClassifier.NOTIF_CAT_PICKUP_UPDATES).size());
        assertEquals(1, ExpiryClassifier.filterNotificationsByCategory(all, ExpiryClassifier.NOTIF_CAT_COMPLETED).size());
        assertEquals(1, ExpiryClassifier.filterNotificationsByCategory(all, ExpiryClassifier.NOTIF_CAT_SYSTEM_ADMIN).size());
    }

    @Test
    public void adminExpiryMonitoringCountsMutuallyExclusiveWithoutDoubleCounting() {
        List<Donation> donations = new ArrayList<>();
        donations.add(makeDonation("1", "Critical Dish", "Ahmedabad", Constants.FOOD_TYPE_VEG, 10, FIXED_NOW_MS + TimeUnit.HOURS.toMillis(1), false));
        donations.add(makeDonation("2", "Urgent Dish", "Ahmedabad", Constants.FOOD_TYPE_VEG, 10, FIXED_NOW_MS + TimeUnit.HOURS.toMillis(5), false));
        donations.add(makeDonation("3", "Soon Dish", "Surat", Constants.FOOD_TYPE_VEG, 10, FIXED_NOW_MS + TimeUnit.HOURS.toMillis(18), false));
        donations.add(makeDonation("4", "Expired Uncollected", "Ahmedabad", Constants.FOOD_TYPE_VEG, 10, FIXED_NOW_MS - TimeUnit.HOURS.toMillis(2), false));

        Donation urgentDistributed = makeDonation("5", "Urgent Rescued", "Vadodara", Constants.FOOD_TYPE_VEG, 10, FIXED_NOW_MS + TimeUnit.HOURS.toMillis(4), true);
        urgentDistributed.setStatus(Constants.STATUS_COMPLETED);
        urgentDistributed.setAvailableQuantity(0);
        urgentDistributed.setCompletedQuantity(10);
        donations.add(urgentDistributed);

        ImpactCalculator.AdminImpactMetrics m = ImpactCalculator.computeAdminImpact(
                Collections.emptyList(), donations, Collections.emptyList(), Collections.emptyList(),
                0L, Long.MAX_VALUE, FIXED_NOW_MS);

        assertEquals(5, m.totalDonations);
        assertEquals(1, m.criticalDonations);
        assertEquals(1, m.urgentDonations);
        assertEquals(1, m.expiringSoonDonations);
        assertEquals(1, m.expiredDonations);
        assertEquals(1, m.expiredUncollectedDonations);
        assertEquals(1, m.completedDonations);
        assertEquals(1, m.urgentDistributedDonations);
        assertEquals(3, m.activeDonations); // 1+1+1 = 3, plus 1 expired + 1 completed = 5 (zero double count)
    }

    private Donation makeDonation(String id, String title, String city, String foodType,
                                  int avail, long expiryMs, boolean explicitUrgent) {
        Donation d = new Donation();
        d.setId(id);
        d.setDonorId("donor_1");
        d.setDonorDisplayName("Green Leaf Restaurant");
        d.setTitle(title);
        d.setCity(city);
        d.setAddress(city + " Central");
        d.setFoodType(foodType);
        d.setTotalQuantity(avail);
        d.setAvailableQuantity(avail);
        d.setUnit("Plates");
        d.setStatus(Constants.STATUS_AVAILABLE);
        d.setCreatedAt(new Timestamp(new Date(FIXED_NOW_MS - TimeUnit.HOURS.toMillis(1))));
        d.setExpiryTime(new Timestamp(new Date(expiryMs)));
        d.setUrgent(explicitUrgent);
        return d;
    }

    private User makeUser(String uid, String role, boolean approved, boolean blocked,
                          String city, double lat, double lng) {
        User u = new User(uid, uid, uid + "@fc.in", "9800000000", role, approved, blocked, Timestamp.now());
        u.setCity(city);
        u.setLatitude(lat);
        u.setLongitude(lng);
        return u;
    }

    private AppNotification makeNotif(String id, String type, String title) {
        AppNotification n = new AppNotification();
        n.setId(id);
        n.setType(type);
        n.setTitle(title);
        n.setMessage("Message for " + title);
        n.setCreatedAt(Timestamp.now());
        return n;
    }
}
