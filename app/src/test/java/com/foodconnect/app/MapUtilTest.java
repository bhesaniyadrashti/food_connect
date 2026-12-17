package com.foodconnect.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.foodconnect.app.utils.MapUtil;

import org.junit.Test;

/**
 * Unit tests for MapUtil distance formatting and invalid coordinate handling.
 */
public class MapUtilTest {

    @Test
    public void calculateDistanceKm_zeroCoords_returnsNegativeOne() {
        assertEquals(-1.0, MapUtil.calculateDistanceKm(0.0, 0.0, 19.0760, 72.8777), 0.0001);
        assertEquals(-1.0, MapUtil.calculateDistanceKm(19.0760, 72.8777, 0.0, 0.0), 0.0001);
    }

    @Test
    public void formatDistance_negative_returnsEmpty() {
        assertEquals("", MapUtil.formatDistance(-1.0));
    }

    @Test
    public void formatDistance_underOneKm_formatsMeters() {
        assertEquals("450 m away", MapUtil.formatDistance(0.45));
    }

    @Test
    public void formatDistance_oneKmOrMore_formatsKilometers() {
        String formatted = MapUtil.formatDistance(3.46);
        assertTrue(formatted.contains("3.5") || formatted.contains("3,5"));
        assertTrue(formatted.endsWith("km away"));
    }
}
