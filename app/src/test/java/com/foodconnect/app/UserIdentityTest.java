package com.foodconnect.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.foodconnect.app.models.User;
import com.foodconnect.app.repositories.VerificationRepository;
import com.foodconnect.app.utils.Constants;

import org.junit.Test;

/**
 * Unit tests for Individual vs Business Donor primary identity and badge resolution.
 */
public class UserIdentityTest {

    @Test
    public void businessDonor_displaysBusinessNameAndAddress() {
        User user = new User();
        user.setRole(Constants.ROLE_DONOR);
        user.setDonorType(Constants.DONOR_TYPE_BUSINESS);
        user.setName("Suresh Shah");
        user.setBusinessName("Royal Restaurant");
        user.setBusinessType("Restaurant");
        user.setBusinessAddress("CG Road, Ahmedabad");

        assertTrue(user.isBusinessDonor());
        assertEquals("Royal Restaurant", user.getDisplayIdentity());
        assertEquals("CG Road, Ahmedabad", user.getEffectiveAddress());
        assertEquals(Constants.BADGE_VERIFIED_RESTAURANT,
                VerificationRepository.resolveSuggestedBadge(user));
    }

    @Test
    public void individualDonor_displaysPersonalNameAndBadge() {
        User user = new User();
        user.setRole(Constants.ROLE_DONOR);
        user.setDonorType(Constants.DONOR_TYPE_INDIVIDUAL);
        user.setName("Rahul Patel");
        user.setAddress("Navrangpura, Ahmedabad");

        assertFalse(user.isBusinessDonor());
        assertEquals("Rahul Patel", user.getDisplayIdentity());
        assertEquals("Navrangpura, Ahmedabad", user.getEffectiveAddress());
        assertEquals(Constants.BADGE_VERIFIED_INDIVIDUAL,
                VerificationRepository.resolveSuggestedBadge(user));
    }

    @Test
    public void hotelDonor_resolvesHotelBadge() {
        User hotel = new User();
        hotel.setRole(Constants.ROLE_DONOR);
        hotel.setDonorType(Constants.DONOR_TYPE_BUSINESS);
        hotel.setBusinessType("Hotel");
        assertEquals(Constants.BADGE_VERIFIED_HOTEL,
                VerificationRepository.resolveSuggestedBadge(hotel));
    }

    @Test
    public void ngoUser_resolvesVerifiedNgoBadge() {
        User ngo = new User();
        ngo.setRole(Constants.ROLE_NGO);
        assertEquals(Constants.BADGE_VERIFIED_NGO,
                VerificationRepository.resolveSuggestedBadge(ngo));
    }
}
