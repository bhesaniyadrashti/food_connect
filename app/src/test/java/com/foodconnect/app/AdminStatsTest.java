package com.foodconnect.app;

import static org.junit.Assert.assertEquals;

import com.foodconnect.app.models.AdminStats;

import org.junit.Test;

/**
 * Unit tests for AdminStats data integrity.
 */
public class AdminStatsTest {

    @Test
    public void adminStats_preservesAllCounts() {
        AdminStats stats = new AdminStats(25, 14, 9, 2, 40, 28, 8);
        assertEquals(25, stats.getTotalUsers());
        assertEquals(14, stats.getTotalDonors());
        assertEquals(9, stats.getApprovedNgos());
        assertEquals(2, stats.getPendingNgos());
        assertEquals(40, stats.getTotalDonations());
        assertEquals(28, stats.getCompletedDonations());
        assertEquals(8, stats.getPendingDonations());
    }
}
