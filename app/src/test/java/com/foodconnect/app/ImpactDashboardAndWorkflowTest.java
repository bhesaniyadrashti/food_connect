package com.foodconnect.app;

import com.foodconnect.app.demo.DemoDataset;
import com.foodconnect.app.demo.DemoDatasetBuilder;
import com.foodconnect.app.demo.DemoIntegrityValidator;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.ImpactCalculator;
import com.foodconnect.app.utils.MapUtil;
import com.google.firebase.Timestamp;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * Verifies Admin Registered Receivers vs Receivers Helped, Accepted-By identity fixes,
 * partial-receipt impact calculations, competing request unavailable handling, India map bounds,
 * and end-to-end demo dataset referential integrity.
 */
public class ImpactDashboardAndWorkflowTest {

    @Test
    public void adminReceiverCountSeparateFromReceiversHelped() {
        long now = System.currentTimeMillis();
        List<User> users = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            User r = new User("rec_" + i, "Receiver " + i, "r" + i + "@fc.in", "980000000" + i,
                    Constants.ROLE_RECEIVER, true, false, Timestamp.now());
            users.add(r);
        }
        for (int i = 0; i < 5; i++) {
            User n = new User("ngo_" + i, "NGO " + i, "n" + i + "@fc.in", "981000000" + i,
                    Constants.ROLE_NGO, true, false, Timestamp.now());
            users.add(n);
        }
        for (int i = 0; i < 5; i++) {
            User d = new User("don_" + i, "Donor " + i, "d" + i + "@fc.in", "982000000" + i,
                    Constants.ROLE_DONOR, true, false, Timestamp.now());
            d.setDonorType(i == 0 ? Constants.DONOR_TYPE_BUSINESS : Constants.DONOR_TYPE_INDIVIDUAL);
            if (i == 0) d.setBusinessName("Green Leaf Restaurant");
            users.add(d);
        }

        List<FoodRequest> requests = new ArrayList<>();
        // 4 unique receivers complete 5 total completed requests (rec_0 completes twice -> must count once)
        requests.add(makeReq("req_1", "don_0", "Green Leaf Restaurant", "Business Donor",
                "rec_0", "Receiver 0", Constants.ROLE_RECEIVER, 5, 5, Constants.REQ_STATUS_COMPLETED, "Plates", now));
        requests.add(makeReq("req_2", "don_1", "Donor 1", "Individual Donor",
                "rec_0", "Receiver 0", Constants.ROLE_RECEIVER, 4, 4, Constants.REQ_STATUS_COMPLETED, "Plates", now));
        requests.add(makeReq("req_3", "don_0", "Green Leaf Restaurant", "Business Donor",
                "rec_1", "Receiver 1", Constants.ROLE_RECEIVER, 6, 6, Constants.REQ_STATUS_COMPLETED, "Plates", now));
        requests.add(makeReq("req_4", "don_0", "Green Leaf Restaurant", "Business Donor",
                "rec_2", "Receiver 2", Constants.ROLE_RECEIVER, 3, 3, Constants.REQ_STATUS_COMPLETED, "Plates", now));
        requests.add(makeReq("req_5", "don_1", "Donor 1", "Individual Donor",
                "rec_3", "Receiver 3", Constants.ROLE_RECEIVER, 7, 7, Constants.REQ_STATUS_COMPLETED, "Plates", now));
        // Non-completed requests for rec_4 & rec_5 must NOT count as receivers helped
        requests.add(makeReq("req_6", "don_0", "Green Leaf Restaurant", "Business Donor",
                "rec_4", "Receiver 4", Constants.ROLE_RECEIVER, 5, 0, Constants.REQ_STATUS_PENDING, "Plates", now));
        requests.add(makeReq("req_7", "don_0", "Green Leaf Restaurant", "Business Donor",
                "rec_5", "Receiver 5", Constants.ROLE_RECEIVER, 5, 0, Constants.REQ_STATUS_REJECTED, "Plates", now));
        // 1 NGO completed request must count under ngosHelped, not receiversHelped
        requests.add(makeReq("req_8", "don_0", "Green Leaf Restaurant", "Business Donor",
                "ngo_0", "NGO 0", Constants.ROLE_NGO, 20, 20, Constants.REQ_STATUS_COMPLETED, "Plates", now));

        ImpactCalculator.AdminImpactMetrics metrics = ImpactCalculator.computeAdminImpact(
                users, Collections.emptyList(), requests, Collections.emptyList(), 0L, Long.MAX_VALUE, now);

        assertEquals(10, metrics.totalRegisteredReceivers);
        assertEquals(5, metrics.totalRegisteredNgos);
        assertEquals(4, metrics.receiversHelped);
        assertEquals(1, metrics.ngosHelped);
        assertEquals(45, metrics.totalMealsDistributed);
        assertEquals(6, metrics.completedRequests);
        assertEquals(1, metrics.pendingRequests);
        assertEquals(1, metrics.rejectedRequests);
    }

    @Test
    public void acceptedByRoleNeverDisplaysNgoForDonorAcceptedRequests() {
        long now = System.currentTimeMillis();
        FoodRequest receiverReq = makeReq("req_rec", "biz_1", "Green Leaf Restaurant", "Business Donor",
                "rec_1", "Riya Shah", Constants.ROLE_RECEIVER, 5, 5, Constants.REQ_STATUS_ACCEPTED, "Plates", now);

        assertEquals("Individual Receiver", receiverReq.getFormattedRequesterRole());
        assertEquals("Green Leaf Restaurant", receiverReq.getEffectiveAcceptedByName());
        assertEquals("Business Donor", receiverReq.getEffectiveAcceptedByRole());
        assertNotEquals("NGO", receiverReq.getEffectiveAcceptedByRole());

        FoodRequest ngoReq = makeReq("req_ngo", "ind_1", "Rahul Patel", "Individual Donor",
                "ngo_1", "Seva Roti Bank", Constants.ROLE_NGO, 10, 10, Constants.REQ_STATUS_ACCEPTED, "Plates", now);
        assertEquals("NGO", ngoReq.getFormattedRequesterRole());
        assertEquals("Rahul Patel", ngoReq.getEffectiveAcceptedByName());
        assertEquals("Individual Donor", ngoReq.getEffectiveAcceptedByRole());

        // Guard against any historical record carrying corrupted "NGO" in acceptedByRole
        FoodRequest legacyBroken = new FoodRequest();
        legacyBroken.setDonorName("Annapurna Kitchen");
        legacyBroken.setDonorRole("Business Donor");
        legacyBroken.setRequesterRole(Constants.ROLE_RECEIVER);
        legacyBroken.setAcceptedByRole("NGO");
        assertNotEquals("NGO", legacyBroken.getEffectiveAcceptedByRole());
        assertEquals("Business Donor", legacyBroken.getEffectiveAcceptedByRole());
    }

    @Test
    public void partialReceiptDifferenceAndMultiRoleImpactAccurate() {
        long now = System.currentTimeMillis();
        User biz = new User("biz_1", "Owner Name", "biz@fc.in", "9800000000",
                Constants.ROLE_DONOR, true, false, Timestamp.now());
        biz.setDonorType(Constants.DONOR_TYPE_BUSINESS);
        biz.setBusinessName("Royal Gujarati Thali House");
        biz.setVerificationBadge(Constants.BADGE_VERIFIED_RESTAURANT);
        biz.setAverageRating(4.8);

        User ngo = new User("ngo_1", "Seva Roti Bank", "ngo@fc.in", "9811111111",
                Constants.ROLE_NGO, true, false, Timestamp.now());

        Map<String, User> userMap = new HashMap<>();
        userMap.put(biz.getUid(), biz);
        userMap.put(ngo.getUid(), ngo);

        Donation d = new Donation();
        d.setId("don_1");
        d.setDonorId("biz_1");
        d.setDonorDisplayName("Royal Gujarati Thali House");
        d.setDonorType(Constants.DONOR_TYPE_BUSINESS);
        d.setTitle("Gujarati Thali");
        d.setFoodType(Constants.FOOD_TYPE_VEG);
        d.setTotalQuantity(20);
        d.setQuantity(20);
        d.setUnit("Plates");
        d.setExpiryTime(new Timestamp(new Date(now + 7200000L)));
        d.setLatitude(23.02);
        d.setLongitude(72.57);
        d.setAddress("Navrangpura, Ahmedabad");
        d.setStatus(Constants.STATUS_PARTIALLY_RESERVED);

        // Accepted 10 plates, NGO confirmed 8 plates received -> impact must use 8, NOT 10 or 20
        FoodRequest completedPartial = makeReq("req_a", "biz_1", "Royal Gujarati Thali House", "Business Donor",
                "ngo_1", "Seva Roti Bank", Constants.ROLE_NGO, 10, 8, Constants.REQ_STATUS_COMPLETED, "Plates", now);
        // Pending & Rejected must be excluded from completed distribution stats
        FoodRequest pendingReq = makeReq("req_b", "biz_1", "Royal Gujarati Thali House", "Business Donor",
                "ngo_1", "Seva Roti Bank", Constants.ROLE_NGO, 5, 0, Constants.REQ_STATUS_PENDING, "Plates", now);

        List<FoodRequest> reqs = new ArrayList<>();
        reqs.add(completedPartial);
        reqs.add(pendingReq);

        ImpactCalculator.DonorImpactMetrics donorMetrics = ImpactCalculator.computeDonorImpact(
                biz, biz.getUid(), Collections.singletonList(d), reqs, 0L, Long.MAX_VALUE, now);
        assertTrue(donorMetrics.isBusinessDonor);
        assertEquals("Royal Gujarati Thali House", donorMetrics.donorIdentity);
        assertEquals(8, donorMetrics.completedMealsDistributed);
        assertEquals(1, donorMetrics.completedPickups);
        assertEquals(1, donorMetrics.ngosHelped);
        assertEquals(0, donorMetrics.receiversHelped);

        ImpactCalculator.NgoImpactMetrics ngoMetrics = ImpactCalculator.computeNgoImpact(
                ngo.getUid(), reqs, userMap, 0L, Long.MAX_VALUE, now);
        assertEquals(8, ngoMetrics.totalMealsReceived);
        assertEquals(1, ngoMetrics.completedPickups);
        assertEquals(1, ngoMetrics.donorsSupportedBy);
        assertEquals(1, ngoMetrics.businessDonorsSupportedBy);
        assertEquals(1, ngoMetrics.donorContributions.size());
        assertEquals("Royal Gujarati Thali House", ngoMetrics.donorContributions.get(0).donorName);
        assertEquals(8, ngoMetrics.donorContributions.get(0).totalUnitsCompleted);
    }

    @Test
    public void indiaBoundsAndDateFiltersWorkAccurately() {
        assertTrue(MapUtil.isWithinIndiaBounds(23.0225, 72.5714)); // Ahmedabad
        assertTrue(MapUtil.isWithinIndiaBounds(19.0760, 72.8777)); // Mumbai
        assertTrue(MapUtil.isWithinIndiaBounds(18.5204, 73.8567)); // Pune
        assertTrue(MapUtil.isWithinIndiaBounds(MapUtil.INDIA_CENTER_LAT, MapUtil.INDIA_CENTER_LNG));

        assertFalse(MapUtil.isWithinIndiaBounds(37.4220, -122.0841)); // Mountain View USA
        assertFalse(MapUtil.isWithinIndiaBounds(40.7128, -74.0060));  // New York USA

        long now = System.currentTimeMillis();
        long[] weekBounds = ImpactCalculator.resolveDateBounds(ImpactCalculator.RANGE_WEEK, 0, 0, now);
        assertEquals(TimeUnit.DAYS.toMillis(7), weekBounds[1] - weekBounds[0]);

        long[] custom = ImpactCalculator.resolveDateBounds(ImpactCalculator.RANGE_CUSTOM, 1000L, 5000L, now);
        assertEquals(1000L, custom[0]);
        assertEquals(5000L, custom[1]);
    }

    @Test
    public void upgradedDemoDatasetPassesAllReferentialAndRoleChecks() {
        long now = System.currentTimeMillis();
        DemoDataset ds = DemoDatasetBuilder.buildBaseDataset(now);
        DemoIntegrityValidator.ValidationResult result = DemoIntegrityValidator.validate(
                ds.users, ds.donations, ds.foodRequests, ds.reviews, ds.notifications, ds.verificationRequests);

        assertTrue("Expected zero integrity errors but got: " + result.errors, result.valid);

        boolean foundUnavailable = false;
        boolean foundAwaitingConfirm = false;
        boolean foundPartialReceiptDiff = false;
        for (FoodRequest fr : ds.foodRequests) {
            if (Constants.REQ_STATUS_UNAVAILABLE.equals(fr.getStatus())) foundUnavailable = true;
            if (Constants.REQ_STATUS_AWAITING_CONFIRMATION.equals(fr.getStatus())) foundAwaitingConfirm = true;
            if (Constants.REQ_STATUS_COMPLETED.equals(fr.getStatus())
                    && fr.getAcceptedQuantity() == 10 && fr.getCompletedQuantity() == 8) {
                foundPartialReceiptDiff = true;
            }
            assertNotEquals("NGO", fr.getEffectiveAcceptedByRole());
        }
        assertTrue(foundUnavailable);
        assertTrue(foundAwaitingConfirm);
        assertTrue(foundPartialReceiptDiff);
    }

    private FoodRequest makeReq(String id,
                              String donorId,
                              String donorName,
                              String donorRole,
                              String requesterId,
                              String requesterName,
                              String requesterRole,
                              int acceptedQty,
                              int completedQty,
                              String status,
                              String unit,
                              long timeMs) {
        FoodRequest r = new FoodRequest();
        r.setId(id);
        r.setDonationId("don_" + id);
        r.setDonationTitle("Sample Food");
        r.setDonorId(donorId);
        r.setDonorName(donorName);
        r.setDonorRole(donorRole);
        r.setRequesterId(requesterId);
        r.setRequesterName(requesterName);
        r.setRequesterRole(requesterRole);
        r.setRequestedQuantity(acceptedQty);
        r.setUnit(unit);
        r.setStatus(status);
        Timestamp ts = new Timestamp(new Date(timeMs));
        r.setCreatedAt(ts);
        r.setUpdatedAt(ts);
        if (!Constants.REQ_STATUS_PENDING.equals(status) && !Constants.REQ_STATUS_REJECTED.equals(status)) {
            r.setAcceptedByUid(donorId);
            r.setAcceptedByName(donorName);
            r.setAcceptedByRole(donorRole);
            r.setAcceptedQuantity(acceptedQty);
            r.setAcceptedAt(ts);
        }
        if (Constants.REQ_STATUS_COMPLETED.equals(status)) {
            r.setDonorHandedOver(true);
            r.setReceiverConfirmed(true);
            r.setCompletedQuantity(completedQty);
            r.setCompletedAt(ts);
        }
        return r;
    }
}
