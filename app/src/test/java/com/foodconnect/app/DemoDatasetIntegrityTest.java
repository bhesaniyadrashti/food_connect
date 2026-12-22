package com.foodconnect.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.foodconnect.app.demo.AhmedabadLocations;
import com.foodconnect.app.demo.DemoDataset;
import com.foodconnect.app.demo.DemoDatasetBuilder;
import com.foodconnect.app.demo.DemoIntegrityValidator;
import com.foodconnect.app.models.AppNotification;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.Review;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;

import org.junit.Test;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Comprehensive verification of DemoDatasetBuilder scale, schema coverage,
 * Ahmedabad coordinates, relationship integrity, and idempotency.
 */
public class DemoDatasetIntegrityTest {

    @Test
    public void baseDataset_meetsAllTargetCountsAndPassesIntegrityChecks() {
        long now = 1_760_000_000_000L;
        DemoDataset ds = DemoDatasetBuilder.buildBaseDataset(now);

        assertEquals(117, ds.users.size());
        int ind = 0, biz = 0, ngo = 0, rec = 0, adm = 0;
        for (User u : ds.users) {
            assertTrue(u.isDemo());
            assertEquals(DemoDatasetBuilder.BASE_BATCH_ID, u.getDemoBatchId());
            if (Constants.ROLE_DONOR.equals(u.getRole())) {
                if (u.isBusinessDonor()) biz++;
                else ind++;
            } else if (Constants.ROLE_NGO.equals(u.getRole())) {
                ngo++;
            } else if (Constants.ROLE_RECEIVER.equals(u.getRole())) {
                rec++;
            } else if (Constants.ROLE_ADMIN.equals(u.getRole())) {
                adm++;
            }
        }
        assertEquals(30, ind);
        assertEquals(30, biz);
        assertEquals(25, ngo);
        assertEquals(30, rec);
        assertEquals(2, adm);

        assertEquals(220, ds.donations.size());
        assertTrue("Expected >= 250 food requests, got " + ds.foodRequests.size(), ds.foodRequests.size() >= 250);
        assertTrue("Expected >= 500 notifications, got " + ds.notifications.size(), ds.notifications.size() >= 500);
        assertTrue("Expected >= 150 reviews, got " + ds.reviews.size(), ds.reviews.size() >= 150);
        assertEquals(45, ds.verificationRequests.size());
        assertEquals(20, ds.reports.size());

        DemoIntegrityValidator.ValidationResult val = DemoIntegrityValidator.validate(
                ds.users, ds.donations, ds.foodRequests, ds.reviews, ds.notifications, ds.verificationRequests);
        assertTrue("Validation errors: " + val.errors, val.valid);
    }

    @Test
    public void baseDataset_coversEveryStatusCategoryUnitAndNotificationState() {
        DemoDataset ds = DemoDatasetBuilder.buildBaseDataset(1_760_000_000_000L);

        Map<String, Integer> donStatuses = ds.getDonationStatusCounts();
        String[] expectedDonStatuses = {
                Constants.STATUS_AVAILABLE, Constants.STATUS_REQUEST_RECEIVED,
                Constants.STATUS_PARTIALLY_RESERVED, Constants.STATUS_FULLY_RESERVED,
                Constants.STATUS_ACCEPTED, Constants.STATUS_PICKUP_SCHEDULED,
                Constants.STATUS_PICKED_UP, Constants.STATUS_COMPLETED,
                Constants.STATUS_EXPIRED, Constants.STATUS_CANCELLED
        };
        for (String st : expectedDonStatuses) {
            assertTrue("Missing donation status: " + st, donStatuses.getOrDefault(st, 0) >= 2);
        }

        Map<String, Integer> reqStatuses = ds.getRequestStatusCounts();
        String[] expectedReqStatuses = {
                Constants.REQ_STATUS_PENDING, Constants.REQ_STATUS_ACCEPTED,
                Constants.REQ_STATUS_REJECTED, Constants.REQ_STATUS_PICKUP_SCHEDULED,
                Constants.REQ_STATUS_PICKED_UP, Constants.REQ_STATUS_COMPLETED,
                Constants.REQ_STATUS_CANCELLED
        };
        for (String st : expectedReqStatuses) {
            assertTrue("Missing request status: " + st, reqStatuses.getOrDefault(st, 0) >= 2);
        }

        Set<String> categories = new HashSet<>();
        Set<String> units = new HashSet<>();
        for (Donation d : ds.donations) {
            categories.add(d.getFoodCategory());
            units.add(d.getUnit());
        }
        assertTrue(categories.contains("Rice and meals"));
        assertTrue(categories.contains("Roti and chapati"));
        assertTrue(categories.contains("Dairy products"));
        assertTrue(categories.contains("Sweets"));
        assertTrue(categories.contains("Other food"));
        assertEquals(7, units.size()); // Plates, Meals, Packets, Kilograms, Grams, Boxes, Pieces

        boolean hasRead = false, hasUnread = false, hasHigh = false, hasNormal = false;
        for (AppNotification n : ds.notifications) {
            if (n.isRead()) hasRead = true; else hasUnread = true;
            if (Constants.NOTIF_PRIORITY_HIGH.equals(n.getPriority())) hasHigh = true; else hasNormal = true;
        }
        assertTrue(hasRead && hasUnread && hasHigh && hasNormal);
        assertEquals(15, AhmedabadLocations.AHMEDABAD_AREAS.size());
    }

    @Test
    public void baseDataset_isDeterministicAndExtraBatchUsesDisjointIds() {
        long now = 1_760_000_000_000L;
        DemoDataset a = DemoDatasetBuilder.buildBaseDataset(now);
        DemoDataset b = DemoDatasetBuilder.buildBaseDataset(now);
        assertEquals(a.totalDocumentCount(), b.totalDocumentCount());
        assertEquals(a.donations.get(0).getId(), b.donations.get(0).getId());
        assertEquals(a.foodRequests.get(0).getId(), b.foodRequests.get(0).getId());

        DemoDataset extra = DemoDatasetBuilder.buildExtraBatch(1, now);
        assertNotEquals(a.demoBatchId, extra.demoBatchId);
        assertNotEquals(a.users.get(0).getUid(), extra.users.get(0).getUid());
        DemoIntegrityValidator.ValidationResult val = DemoIntegrityValidator.validate(
                extra.users, extra.donations, extra.foodRequests, extra.reviews, extra.notifications, extra.verificationRequests);
        assertTrue("Extra batch validation errors: " + val.errors, val.valid);
    }

    @Test
    public void validator_detectsNegativeQuantityAndSelfReviewsSafelyInMemory() {
        DemoDataset ds = DemoDatasetBuilder.buildBaseDataset(1_760_000_000_000L);
        Donation d0 = ds.donations.get(0);
        d0.setAvailableQuantity(-5);
        Review badReview = ds.reviews.get(0);
        badReview.setReviewerId(badReview.getTargetUserId());

        DemoIntegrityValidator.ValidationResult res = DemoIntegrityValidator.validate(
                ds.users, ds.donations, ds.foodRequests, ds.reviews, ds.notifications, ds.verificationRequests);
        assertFalse(res.valid);
        assertTrue(res.errors.size() >= 2);
    }
}
