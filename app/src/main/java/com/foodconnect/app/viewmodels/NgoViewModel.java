package com.foodconnect.app.viewmodels;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.User;
import com.foodconnect.app.repositories.NgoRepository;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.MapUtil;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * ViewModel for NGO dashboard: manages real-time available donations, distance/foodType/expiry filters,
 * NGO location coordinates, accepted pickups, and atomic status transitions.
 */
public class NgoViewModel extends ViewModel {

    public static class FilterCriteria {
        public final double maxDistanceKm; // <= 0 means All
        public final String foodType;      // null or empty means All
        public final int maxExpiryHours;   // <= 0 means All

        public FilterCriteria(double maxDistanceKm, String foodType, int maxExpiryHours) {
            this.maxDistanceKm = maxDistanceKm;
            this.foodType = foodType;
            this.maxExpiryHours = maxExpiryHours;
        }

        public boolean hasActiveFilters() {
            return maxDistanceKm > 0 || (foodType != null && !foodType.isEmpty()) || maxExpiryHours > 0;
        }
    }

    private final NgoRepository ngoRepository;
    private final MutableLiveData<Resource<List<Donation>>> rawAvailableLiveData = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<Donation>>> myPickupsLiveData = new MutableLiveData<>();
    private final MutableLiveData<FilterCriteria> filterLiveData =
            new MutableLiveData<>(new FilterCriteria(0, "", 0));
    private final MutableLiveData<double[]> userLocationLiveData =
            new MutableLiveData<>(new double[]{0.0, 0.0});
    private final MediatorLiveData<Resource<List<Donation>>> filteredAvailableLiveData =
            new MediatorLiveData<>();

    private ListenerRegistration availableListener;
    private ListenerRegistration pickupsListener;

    public NgoViewModel() {
        this.ngoRepository = new NgoRepository();

        filteredAvailableLiveData.addSource(rawAvailableLiveData, res -> recomputeFiltered());
        filteredAvailableLiveData.addSource(filterLiveData, criteria -> recomputeFiltered());
        filteredAvailableLiveData.addSource(userLocationLiveData, coords -> recomputeFiltered());
    }

    public LiveData<Resource<List<Donation>>> getFilteredAvailableDonations() {
        if (availableListener == null) {
            availableListener = ngoRepository.observeAvailableDonations(rawAvailableLiveData);
        }
        return filteredAvailableLiveData;
    }

    public void refreshAvailableDonations() {
        if (availableListener != null) {
            availableListener.remove();
            availableListener = null;
        }
        availableListener = ngoRepository.observeAvailableDonations(rawAvailableLiveData);
    }

    public LiveData<Resource<List<Donation>>> getMyPickups() {
        if (pickupsListener == null) {
            pickupsListener = ngoRepository.observeMyPickups(myPickupsLiveData);
        }
        return myPickupsLiveData;
    }

    public void refreshMyPickups() {
        if (pickupsListener != null) {
            pickupsListener.remove();
            pickupsListener = null;
        }
        pickupsListener = ngoRepository.observeMyPickups(myPickupsLiveData);
    }

    public void setUserLocation(double lat, double lng) {
        userLocationLiveData.setValue(new double[]{lat, lng});
        ngoRepository.updateNgoLocation(lat, lng);
    }

    public double[] getUserLocation() {
        double[] coords = userLocationLiveData.getValue();
        return coords != null ? coords : new double[]{0.0, 0.0};
    }

    public void setFilters(FilterCriteria criteria) {
        filterLiveData.setValue(criteria);
    }

    public FilterCriteria getCurrentFilters() {
        FilterCriteria c = filterLiveData.getValue();
        return c != null ? c : new FilterCriteria(0, "", 0);
    }

    private void recomputeFiltered() {
        Resource<List<Donation>> raw = rawAvailableLiveData.getValue();
        if (raw == null) {
            return;
        }
        if (raw.status != Resource.Status.SUCCESS) {
            filteredAvailableLiveData.setValue(raw);
            return;
        }

        List<Donation> source = raw.data != null ? raw.data : Collections.emptyList();
        FilterCriteria criteria = getCurrentFilters();
        double[] coords = getUserLocation();
        double userLat = coords[0];
        double userLng = coords[1];
        long now = System.currentTimeMillis();

        List<Donation> filtered = new ArrayList<>();
        for (Donation d : source) {
            if (DateUtil.isExpired(d.getExpiryTime())) {
                continue;
            }
            if (criteria.foodType != null && !criteria.foodType.isEmpty()
                    && !criteria.foodType.equals(d.getFoodType())) {
                continue;
            }
            if (criteria.maxExpiryHours > 0 && d.getExpiryTime() != null) {
                long maxMs = now + TimeUnit.HOURS.toMillis(criteria.maxExpiryHours);
                if (d.getExpiryTime().toDate().getTime() > maxMs) {
                    continue;
                }
            }
            if (criteria.maxDistanceKm > 0 && (userLat != 0.0 || userLng != 0.0)) {
                double distKm = MapUtil.calculateDistanceKm(
                        userLat, userLng, d.getLatitude(), d.getLongitude());
                if (distKm < 0 || distKm > criteria.maxDistanceKm) {
                    continue;
                }
            }
            filtered.add(d);
        }

        if (userLat != 0.0 || userLng != 0.0) {
            filtered.sort((a, b) -> Double.compare(
                    MapUtil.calculateDistanceKm(userLat, userLng, a.getLatitude(), a.getLongitude()),
                    MapUtil.calculateDistanceKm(userLat, userLng, b.getLatitude(), b.getLongitude())
            ));
        }

        filteredAvailableLiveData.setValue(Resource.success(filtered));
    }

    public LiveData<Resource<Donation>> getDonationById(@NonNull String donationId) {
        return ngoRepository.getDonationById(donationId);
    }

    public LiveData<Resource<User>> getDonorDetails(@NonNull String donorUid) {
        return ngoRepository.getDonorDetails(donorUid);
    }

    public LiveData<Resource<String>> acceptDonation(@NonNull String donationId) {
        return ngoRepository.acceptDonation(donationId);
    }

    public LiveData<Resource<String>> updatePickupStatus(@NonNull String donationId,
                                                         @NonNull String expectedCurrentStatus,
                                                         @NonNull String newStatus) {
        return ngoRepository.updatePickupStatus(donationId, expectedCurrentStatus, newStatus);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        if (availableListener != null) {
            availableListener.remove();
            availableListener = null;
        }
        if (pickupsListener != null) {
            pickupsListener.remove();
            pickupsListener = null;
        }
    }
}
