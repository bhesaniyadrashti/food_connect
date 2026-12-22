package com.foodconnect.app;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.MapUtil;
import com.foodconnect.app.viewmodels.NgoViewModel;

import org.junit.Test;

/**
 * Unit tests for Phase 4 search/filter criteria flags and India city coordinate presets.
 */
public class DonationFilterTest {

    @Test
    public void defaultCriteria_hasNoActiveFilters() {
        NgoViewModel.FilterCriteria criteria = new NgoViewModel.FilterCriteria(
                0, "", "", 0, 0, false, false, false, NgoViewModel.SORT_NEAREST);
        assertFalse(criteria.hasActiveFilters());
    }

    @Test
    public void extraFilters_markCriteriaActive() {
        NgoViewModel.FilterCriteria urgent = new NgoViewModel.FilterCriteria(
                0, "", "", 0, 0, true, false, false, NgoViewModel.SORT_EARLIEST_EXPIRY);
        NgoViewModel.FilterCriteria category = new NgoViewModel.FilterCriteria(
                0, Constants.FOOD_TYPE_VEG, "Cooked Meals", 0, 5, false, false, true, NgoViewModel.SORT_NEWEST);

        assertTrue(urgent.hasActiveFilters());
        assertTrue(category.hasActiveFilters());
    }

    @Test
    public void indiaMapDefaults_centerInsideIndiaAndContainAhmedabad() {
        // India geographic bounds check (lat 6..38, lng 68..98)
        assertTrue(MapUtil.INDIA_CENTER_LAT > 6.0 && MapUtil.INDIA_CENTER_LAT < 38.0);
        assertTrue(MapUtil.INDIA_CENTER_LNG > 68.0 && MapUtil.INDIA_CENTER_LNG < 98.0);

        boolean hasAhmedabad = false;
        for (MapUtil.CityPreset preset : MapUtil.INDIAN_CITIES) {
            if (preset.name.contains("Ahmedabad")) {
                hasAhmedabad = true;
                assertTrue(preset.lat > 22.5 && preset.lat < 23.5);
                assertTrue(preset.lng > 72.0 && preset.lng < 73.0);
            }
        }
        assertTrue(hasAhmedabad);
    }
}
