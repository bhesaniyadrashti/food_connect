package com.foodconnect.app;

import static org.junit.Assert.assertEquals;

import com.foodconnect.app.models.Donation;
import com.foodconnect.app.utils.Constants;

import org.junit.Test;

/**
 * Unit tests for partial food quantity invariants and fallback getters.
 */
public class DonationQuantityTest {

    @Test
    public void legacyDonation_withoutPartialFields_derivesCorrectAvailableQuantity() {
        Donation legacy = new Donation();
        legacy.setQuantity(15);
        legacy.setStatus(Constants.STATUS_AVAILABLE);

        assertEquals(15, legacy.getEffectiveTotalQuantity());
        assertEquals(0, legacy.getEffectiveReservedQuantity());
        assertEquals(15, legacy.getEffectiveAvailableQuantity());
        assertEquals("Meals", legacy.getEffectiveUnit());
        assertEquals("Cooked Meals", legacy.getEffectiveCategory());
    }

    @Test
    public void partialReservationSequence_tracksReservedAndRemainingAccurately() {
        Donation donation = new Donation();
        donation.setTotalQuantity(20);
        donation.setReservedQuantity(0);
        donation.setAvailableQuantity(20);
        donation.setUnit("Dishes");
        donation.setStatus(Constants.STATUS_AVAILABLE);

        // Step 1: Donor accepts NGO A's request for 10 dishes
        int acceptA = 10;
        donation.setReservedQuantity(donation.getReservedQuantity() + acceptA);
        donation.setAvailableQuantity(donation.getTotalQuantity() - donation.getReservedQuantity());
        donation.setStatus(Constants.STATUS_PARTIALLY_RESERVED);

        assertEquals(20, donation.getEffectiveTotalQuantity());
        assertEquals(10, donation.getEffectiveReservedQuantity());
        assertEquals(10, donation.getEffectiveAvailableQuantity());

        // Step 2: Donor accepts NGO B's request for 5 dishes
        int acceptB = 5;
        donation.setReservedQuantity(donation.getReservedQuantity() + acceptB);
        donation.setAvailableQuantity(donation.getTotalQuantity() - donation.getReservedQuantity());

        assertEquals(15, donation.getEffectiveReservedQuantity());
        assertEquals(5, donation.getEffectiveAvailableQuantity());

        // Step 3: Donor accepts Receiver C's request for remaining 5 dishes -> Fully Reserved
        int acceptC = 5;
        donation.setReservedQuantity(donation.getReservedQuantity() + acceptC);
        donation.setAvailableQuantity(donation.getTotalQuantity() - donation.getReservedQuantity());
        donation.setStatus(Constants.STATUS_FULLY_RESERVED);

        assertEquals(20, donation.getEffectiveReservedQuantity());
        assertEquals(0, donation.getEffectiveAvailableQuantity());

        // Step 4: NGO B cancels their 5-dish pickup -> restores 5 dishes available
        donation.setReservedQuantity(donation.getReservedQuantity() - acceptB);
        donation.setAvailableQuantity(donation.getTotalQuantity() - donation.getReservedQuantity());
        donation.setStatus(Constants.STATUS_PARTIALLY_RESERVED);

        assertEquals(15, donation.getEffectiveReservedQuantity());
        assertEquals(5, donation.getEffectiveAvailableQuantity());
    }
}
