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
import com.foodconnect.app.utils.ExpiryClassifier;
import com.foodconnect.app.utils.MapUtil;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * ViewModel for NGO/Receiver discovery: manages real-time available & partially reserved donations,
 * search query, multi-criteria filters, sorting, NGO/Receiver location, and community map users.
 */
public class NgoViewModel extends ViewModel {

    public static final int SORT_NEAREST = 0;
    public static final int SORT_NEWEST = 1;
    public static final int SORT_HIGHEST_RATED = 2;
    public static final int SORT_EARLIEST_EXPIRY = 3;

    public static class FilterCriteria {
        public final double maxDistanceKm;    // <= 0 means All
        public final String foodType;         // null or empty means All
        public final String foodCategory;     // null or empty means All
        public final int maxExpiryHours;      // <= 0 means All
        public final int minAvailableQty;     // <= 0 means Any
        public final boolean urgentOnly;
        public final boolean newlyAddedOnly;
        public final boolean verifiedOnly;
        public final int sortBy;
        public final String cityFilter;       // null or empty means All Cities
        public final String expiryTierFilter; // null or empty means All Available Food

        public FilterCriteria(double maxDistanceKm,
                              String foodType,
                              int maxExpiryHours) {
            this(maxDistanceKm, foodType, "", maxExpiryHours, 0, false, false, false, SORT_EAREST_EXPIRY_OR_NEAREST, "", "");
        }

        public FilterCriteria(double maxDistanceKm,
                              String foodType,
                              String foodCategory,
                              int maxExpiryHours,
                              int minAvailableQty,
                              boolean urgentOnly,
                              boolean newlyAddedOnly,
                              boolean verifiedOnly,
                              int sortBy) {
            this(maxDistanceKm, foodType, foodCategory, maxExpiryHours, minAvailableQty,
                    urgentOnly, newlyAddedOnly, verifiedOnly, sortBy, "", "");
        }

        public FilterCriteria(double maxDistanceKm,
                              String foodType,
                              String foodCategory,
                              int maxExpiryHours,
                              int minAvailableQty,
                              boolean urgentOnly,
                              boolean newlyAddedOnly,
                              boolean verifiedOnly,
                              int sortBy,
                              String cityFilter,
                              String expiryTierFilter) {
            this.maxDistanceKm = maxDistanceKm;
            this.foodType = foodType;
            this.foodCategory = foodCategory;
            this.maxExpiryHours = maxExpiryHours;
            this.minAvailableQty = minAvailableQty;
            this.urgentOnly = urgentOnly;
            this.newlyAddedOnly = newlyAddedOnly;
            this.verifiedOnly = verifiedOnly;
            this.sortBy = sortBy;
            this.cityFilter = cityFilter != null ? cityFilter.trim() : "";
            this.expiryTierFilter = expiryTierFilter != null ? expiryTierFilter.trim() : "";
        }

        public boolean hasActiveFilters() {
            return maxDistanceKm > 0
                    || (foodType != null && !foodType.isEmpty())
                    || (foodCategory != null && !foodCategory.isEmpty())
                    || maxExpiryHours > 0
                    || minAvailableQty > 0
                    || urgentOnly
                    || newlyAddedOnly
                    || verifiedOnly
                    || (cityFilter != null && !cityFilter.isEmpty())
                    || (expiryTierFilter != null && !expiryTierFilter.isEmpty());
        }
    }

    private static final int SORT_EAREST_EXPIRY_OR_NEAREST = SORT_NEAREST;

    private final NgoRepository ngoRepository;
    private final MutableLiveData<Resource<List<Donation>>> rawAvailableLiveData = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<Donation>>> myPickupsLiveData = new MutableLiveData<>();
    private final MutableLiveData<List<User>> communityUsersLiveData = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<FilterCriteria> filterLiveData =
            new MutableLiveData<>(new FilterCriteria(0, "", "", 0, 0, false, false, false, SORT_NEAREST));
    private final MutableLiveData<String> searchQueryLiveData = new MutableLiveData<>("");
    private final MutableLiveData<double[]> userLocationLiveData =
            new MutableLiveData<>(new double[]{0.0, 0.0});
    private final MediatorLiveData<Resource<List<Donation>>> filteredAvailableLiveData =
            new MediatorLiveData<>();

    private ListenerRegistration availableListener;
    private ListenerRegistration pickupsListener;
    private ListenerRegistration communityUsersListener;

    public NgoViewModel() {
        this.ngoRepository = new NgoRepository();

        filteredAvailableLiveData.addSource(rawAvailableLiveData, res -> recomputeFiltered());
        filteredAvailableLiveData.addSource(filterLiveData, criteria -> recomputeFiltered());
        filteredAvailableLiveData.addSource(searchQueryLiveData, q -> recomputeFiltered());
        filteredAvailableLiveData.addSource(userLocationLiveData, coords -> recomputeFiltered());
    }

    public LiveData<Resource<List<Donation>>> getFilteredAvailableDonations() {
        if (availableListener == null) {
            availableListener = ngoRepository.observeAvailableDonations(rawAvailableLiveData);
        }
        return filteredAvailableLiveData;
    }

    public LiveData<List<User>> getCommunityUsers() {
        if (communityUsersListener == null) {
            communityUsersListener = ngoRepository.observeCommunityUsers(communityUsersLiveData);
        }
        return communityUsersLiveData;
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

    public void setSearchQuery(String query) {
        searchQueryLiveData.setValue(query != null ? query.trim() : "");
    }

    public String getSearchQuery() {
        String q = searchQueryLiveData.getValue();
        return q != null ? q : "";
    }

    public void setFilters(FilterCriteria criteria) {
        filterLiveData.setValue(criteria);
    }

    public void setExpiryTierFilter(String expiryTier) {
        FilterCriteria cur = getCurrentFilters();
        setFilters(new FilterCriteria(
                cur.maxDistanceKm,
                cur.foodType,
                cur.foodCategory,
                cur.maxExpiryHours,
                cur.minAvailableQty,
                cur.urgentOnly,
                cur.newlyAddedOnly,
                cur.verifiedOnly,
                cur.sortBy,
                cur.cityFilter,
                expiryTier != null ? expiryTier : ""
        ));
    }

    public void setCityFilter(String city) {
        FilterCriteria cur = getCurrentFilters();
        setFilters(new FilterCriteria(
                cur.maxDistanceKm,
                cur.foodType,
                cur.foodCategory,
                cur.maxExpiryHours,
                cur.minAvailableQty,
                cur.urgentOnly,
                cur.newlyAddedOnly,
                cur.verifiedOnly,
                cur.sortBy,
                city != null ? city : "",
                cur.expiryTierFilter
        ));
    }

    public FilterCriteria getCurrentFilters() {
        FilterCriteria c = filterLiveData.getValue();
        return c != null ? c : new FilterCriteria(0, "", "", 0, 0, false, false, false, SORT_NEAREST, "", "");
    }

    /**
     * Pure helper shared by NgoViewModel and unit tests so List View and Map View apply
     * identical Expiry Tier, City, Category, FoodType, Distance, Search, and Sorting rules.
     */
    @NonNull
    public static List<Donation> filterAndSort(@NonNull List<Donation> source,
                                               @NonNull FilterCriteria criteria,
                                               @NonNull String rawQuery,
                                               double userLat,
                                               double userLng,
                                               long nowMs) {
        String query = rawQuery.trim().toLowerCase(Locale.getDefault());
        boolean viewingExpiredHistory = ExpiryClassifier.TIER_EXPIRED.equals(criteria.expiryTierFilter);

        List<Donation> filtered = new ArrayList<>();
        for (Donation d : source) {
            if (d == null) {
                continue;
            }
            String tier = ExpiryClassifier.classify(d, nowMs);
            if (viewingExpiredHistory) {
                if (!ExpiryClassifier.TIER_EXPIRED.equals(tier)) {
                    continue;
                }
            } else {
                if (!ExpiryClassifier.isEligibleActive(d, nowMs)) {
                    continue;
                }
                if (criteria.expiryTierFilter != null && !criteria.expiryTierFilter.isEmpty()
                        && !criteria.expiryTierFilter.equals(tier)) {
                    continue;
                }
            }

            if (criteria.cityFilter != null && !criteria.cityFilter.isEmpty()) {
                String cNorm = criteria.cityFilter.toLowerCase(Locale.getDefault());
                String dCity = d.getCity() != null ? d.getCity().toLowerCase(Locale.getDefault()) : "";
                String dAddr = d.getAddress() != null ? d.getAddress().toLowerCase(Locale.getDefault()) : "";
                if (!dCity.contains(cNorm) && !dAddr.contains(cNorm)) {
                    continue;
                }
            }

            if (!query.isEmpty()) {
                String title = d.getTitle() != null ? d.getTitle().toLowerCase(Locale.getDefault()) : "";
                String addr = d.getAddress() != null ? d.getAddress().toLowerCase(Locale.getDefault()) : "";
                String city = d.getCity() != null ? d.getCity().toLowerCase(Locale.getDefault()) : "";
                String donor = d.getDonorDisplayName() != null ? d.getDonorDisplayName().toLowerCase(Locale.getDefault()) : "";
                String cat = d.getEffectiveCategory().toLowerCase(Locale.getDefault());
                if (!title.contains(query) && !addr.contains(query) && !city.contains(query)
                        && !donor.contains(query) && !cat.contains(query)) {
                    continue;
                }
            }
            if (criteria.foodType != null && !criteria.foodType.isEmpty()
                    && !criteria.foodType.equals(d.getFoodType())) {
                continue;
            }
            if (criteria.foodCategory != null && !criteria.foodCategory.isEmpty()
                    && !criteria.foodCategory.equalsIgnoreCase(d.getEffectiveCategory())) {
                continue;
            }
            if (criteria.minAvailableQty > 0
                    && d.getEffectiveAvailableQuantity() < criteria.minAvailableQty) {
                continue;
            }
            if (criteria.urgentOnly
                    && !ExpiryClassifier.TIER_URGENT.equals(tier)
                    && !ExpiryClassifier.TIER_CRITICAL.equals(tier)) {
                continue;
            }
            if (criteria.newlyAddedOnly && !DateUtil.isNewlyAdded(d.getCreatedAt())) {
                continue;
            }
            if (criteria.verifiedOnly
                    && (d.getDonorVerifiedBadge() == null || d.getDonorVerifiedBadge().trim().isEmpty())) {
                continue;
            }
            if (criteria.maxExpiryHours > 0 && d.getExpiryTime() != null) {
                long maxMs = nowMs + TimeUnit.HOURS.toMillis(criteria.maxExpiryHours);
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

        sortDonationsStatic(filtered, criteria.sortBy, userLat, userLng);
        return filtered;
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
        double[] coords = getUserLocation();
        List<Donation> filtered = filterAndSort(
                source,
                getCurrentFilters(),
                getSearchQuery(),
                coords[0],
                coords[1],
                System.currentTimeMillis()
        );
        filteredAvailableLiveData.setValue(Resource.success(filtered));
    }

    private static void sortDonationsStatic(List<Donation> list, int sortBy, double userLat, double userLng) {
        switch (sortBy) {
            case SORT_NEWEST:
                list.sort((a, b) -> Long.compare(
                        b.getCreatedAt() != null ? b.getCreatedAt().toDate().getTime() : 0L,
                        a.getCreatedAt() != null ? a.getCreatedAt().toDate().getTime() : 0L
                ));
                break;
            case SORT_HIGHEST_RATED:
                list.sort((a, b) -> Double.compare(b.getDonorAverageRating(), a.getDonorAverageRating()));
                break;
            case SORT_EARLIEST_EXPIRY:
                list.sort((a, b) -> Long.compare(
                        a.getExpiryTime() != null ? a.getExpiryTime().toDate().getTime() : Long.MAX_VALUE,
                        b.getExpiryTime() != null ? b.getExpiryTime().toDate().getTime() : Long.MAX_VALUE
                ));
                break;
            case SORT_NEAREST:
            default:
                if (userLat != 0.0 || userLng != 0.0) {
                    list.sort((a, b) -> Double.compare(
                            distanceOrMaxStatic(userLat, userLng, a),
                            distanceOrMaxStatic(userLat, userLng, b)
                    ));
                } else {
                    list.sort((a, b) -> Long.compare(
                            a.getExpiryTime() != null ? a.getExpiryTime().toDate().getTime() : Long.MAX_VALUE,
                            b.getExpiryTime() != null ? b.getExpiryTime().toDate().getTime() : Long.MAX_VALUE
                    ));
                }
                break;
        }
    }

    private static double distanceOrMaxStatic(double userLat, double userLng, Donation d) {
        double km = MapUtil.calculateDistanceKm(userLat, userLng, d.getLatitude(), d.getLongitude());
        return km < 0 ? Double.MAX_VALUE : km;
    }

    public LiveData<Resource<Donation>> getDonationById(@NonNull String donationId) {
        return ngoRepository.getDonationById(donationId);
    }

    public LiveData<Resource<User>> getDonorDetails(@NonNull String donorUid) {
        return ngoRepository.getDonorDetails(donorUid);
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
        if (communityUsersListener != null) {
            communityUsersListener.remove();
            communityUsersListener = null;
        }
    }
}
