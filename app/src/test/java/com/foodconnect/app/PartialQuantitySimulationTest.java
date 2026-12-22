package com.foodconnect.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.foodconnect.app.demo.DemoDataset;
import com.foodconnect.app.demo.DemoDatasetBuilder;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.utils.Constants;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * Tests the Part 4 Partial Quantity Gujarati Thali (50 plates) scenario and
 * concurrency / overbooking / cancellation / unit-matching rules.
 */
public class PartialQuantitySimulationTest {

    @Test
    public void gujaratiThali50Plates_matchesAllFourScenariosWithoutOverbooking() {
        DemoDataset ds = DemoDatasetBuilder.buildBaseDataset(1_760_000_000_000L);
        Donation thali = ds.donations.get(0);

        assertEquals("Gujarati Thali", thali.getTitle());
        assertEquals("Plates", thali.getUnit());
        assertEquals(50, thali.getTotalQuantity());
        assertEquals(30, thali.getReservedQuantity()); // 15 + 10 + 5 accepted
        assertEquals(20, thali.getAvailableQuantity()); // 20 remaining available
        assertEquals(Constants.STATUS_PARTIALLY_RESERVED, thali.getStatus());

        List<FoodRequest> thaliReqs = new ArrayList<>();
        for (FoodRequest r : ds.foodRequests) {
            if (thali.getId().equals(r.getDonationId())) {
                thaliReqs.add(r);
            }
        }
        assertEquals(4, thaliReqs.size());
        assertEquals(15, thaliReqs.get(0).getRequestedQuantity());
        assertEquals(Constants.REQ_STATUS_ACCEPTED, thaliReqs.get(0).getStatus());
        assertEquals(10, thaliReqs.get(1).getRequestedQuantity());
        assertEquals(5, thaliReqs.get(2).getRequestedQuantity());
        assertEquals(20, thaliReqs.get(3).getRequestedQuantity());
        assertEquals(Constants.REQ_STATUS_PENDING, thaliReqs.get(3).getStatus());

        // Scenario 4: Another requester attempts to request 25 plates when only 20 remain -> must fail
        int attemptedRequest = 25;
        assertFalse(canAcceptOrRequest(thali, attemptedRequest, "Plates"));

        // Wrong unit attempt -> must fail
        assertFalse(canAcceptOrRequest(thali, 10, "Kilograms"));

        // Concurrent accept simulation on remaining 20 plates: NGO C accepts 20 -> becomes 0 available; 2nd concurrent 5 fails
        assertTrue(reserveAtomically(thali, 20, "Plates"));
        assertEquals(50, thali.getReservedQuantity());
        assertEquals(0, thali.getAvailableQuantity());
        assertEquals(Constants.STATUS_FULLY_RESERVED, thali.getStatus());
        assertFalse(reserveAtomically(thali, 5, "Plates"));

        // Eligible cancellation restores availability cleanly
        releaseAtomically(thali, 10);
        assertEquals(40, thali.getReservedQuantity());
        assertEquals(10, thali.getAvailableQuantity());
        assertEquals(Constants.STATUS_PARTIALLY_RESERVED, thali.getStatus());
    }

    @Test
    public void baseDataset_containsAtLeastFortyPartialQuantityDonations() {
        DemoDataset ds = DemoDatasetBuilder.buildBaseDataset(1_760_000_000_000L);
        int multiReqOrPartial = 0;
        for (Donation d : ds.donations) {
            if (Constants.STATUS_PARTIALLY_RESERVED.equals(d.getStatus())
                    || (d.getReservedQuantity() > 0 && d.getAvailableQuantity() > 0)
                    || d.getRequestCount() >= 2) {
                multiReqOrPartial++;
            }
            assertTrue("Negative available qty in " + d.getId(), d.getAvailableQuantity() >= 0);
            assertTrue("Negative reserved qty in " + d.getId(), d.getReservedQuantity() >= 0);
        }
        assertTrue("Expected >= 40 partial-quantity donations, found " + multiReqOrPartial,
                multiReqOrPartial >= 40);
    }

    private boolean canAcceptOrRequest(Donation d, int qty, String unit) {
        return qty > 0
                && unit != null && unit.equals(d.getUnit())
                && qty <= d.getAvailableQuantity()
                && !Constants.STATUS_EXPIRED.equals(d.getStatus())
                && !Constants.STATUS_CANCELLED.equals(d.getStatus());
    }

    private boolean reserveAtomically(Donation d, int qty, String unit) {
        if (!canAcceptOrRequest(d, qty, unit)) {
            return false;
        }
        d.setReservedQuantity(d.getReservedQuantity() + qty);
        d.setAvailableQuantity(d.getTotalQuantity() - d.getReservedQuantity());
        d.setStatus(d.getAvailableQuantity() == 0
                ? Constants.STATUS_FULLY_RESERVED
                : Constants.STATUS_PARTIALLY_RESERVED);
        return true;
    }

    private void releaseAtomically(Donation d, int qty) {
        d.setReservedQuantity(Math.max(0, d.getReservedQuantity() - qty));
        d.setAvailableQuantity(d.getTotalQuantity() - d.getReservedQuantity());
        d.setStatus(d.getReservedQuantity() == 0
                ? Constants.STATUS_AVAILABLE
                : Constants.STATUS_PARTIALLY_RESERVED);
    }
}
