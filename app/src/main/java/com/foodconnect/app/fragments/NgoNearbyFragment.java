package com.foodconnect.app.fragments;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.foodconnect.app.R;
import com.foodconnect.app.activities.NgoDonationDetailActivity;
import com.foodconnect.app.adapters.NgoDonationAdapter;
import com.foodconnect.app.databinding.DialogNgoFiltersBinding;
import com.foodconnect.app.databinding.FragmentNgoNearbyBinding;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.ExpiryClassifier;
import com.foodconnect.app.utils.MapUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.PermissionUtil;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.viewmodels.NgoViewModel;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Collections;
import java.util.List;

/**
 * Nearby Available Donations screen for NGOs with List/Map toggle and Distance/FoodType/Expiry filters.
 */
public class NgoNearbyFragment extends Fragment {

    private static final String TAG_MAP_CHILD = "tag_nearby_map_child";

    private FragmentNgoNearbyBinding binding;
    private NgoViewModel ngoViewModel;
    private NgoDonationAdapter adapter;
    private FusedLocationProviderClient fusedLocationClient;
    private NearbyDonationsMapFragment mapFragment;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (PermissionUtil.hasLocationPermission(requireContext())) {
                    fetchNgoLocation();
                } else if (!PermissionUtil.shouldShowLocationRationale(requireActivity())) {
                    PermissionUtil.showSettingsRedirectDialog(
                            requireActivity(),
                            getString(R.string.permission_location_title),
                            getString(R.string.permission_location_rationale)
                    );
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentNgoNearbyBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ngoViewModel = new ViewModelProvider(requireActivity()).get(NgoViewModel.class);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        adapter = new NgoDonationAdapter(this::openDonationDetail);
        binding.recyclerNearby.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerNearby.setAdapter(adapter);

        initMapFragment();
        setupListeners();
        requestLocationForDistances();
        observeNearbyDonations();
    }

    private void initMapFragment() {
        Fragment existing = getChildFragmentManager().findFragmentByTag(TAG_MAP_CHILD);
        if (existing instanceof NearbyDonationsMapFragment) {
            mapFragment = (NearbyDonationsMapFragment) existing;
        } else {
            mapFragment = new NearbyDonationsMapFragment();
            getChildFragmentManager()
                    .beginTransaction()
                    .replace(R.id.mapViewContainer, mapFragment, TAG_MAP_CHILD)
                    .commit();
        }
        mapFragment.setOnDonationPreviewClickListener(this::openDonationDetail);
        mapFragment.setOnManualLocationListener((lat, lng) -> {
            if (isAdded()) {
                ngoViewModel.setUserLocation(lat, lng);
                adapter.setUserLocation(lat, lng);
            }
        });
    }

    private void setupListeners() {
        binding.etSearchDonations.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                ngoViewModel.setSearchQuery(s != null ? s.toString() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        binding.swipeRefresh.setColorSchemeResources(R.color.md_theme_primary);
        binding.swipeRefresh.setOnRefreshListener(() -> {
            if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            ngoViewModel.refreshAvailableDonations();
        });

        binding.toggleViewMode.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) {
                return;
            }
            boolean isMap = checkedId == R.id.btnMapView;
            binding.swipeRefresh.setVisibility(isMap ? View.GONE : View.VISIBLE);
            binding.mapViewContainer.setVisibility(isMap ? View.VISIBLE : View.GONE);
            if (isMap && mapFragment != null) {
                mapFragment.setActiveCityFilter(ngoViewModel.getCurrentFilters().cityFilter);
                mapFragment.onMapViewShown();
            }
        });

        binding.chipGroupExpiryTierQuick.setOnCheckedStateChangeListener((group, checkedIds) -> {
            String tier = "";
            if (checkedIds.contains(R.id.chipTierNormal)) {
                tier = ExpiryClassifier.TIER_NORMAL;
            } else if (checkedIds.contains(R.id.chipTierExpiringSoon)) {
                tier = ExpiryClassifier.TIER_EXPIRING_SOON;
            } else if (checkedIds.contains(R.id.chipTierCritical)) {
                tier = ExpiryClassifier.TIER_CRITICAL;
            } else if (checkedIds.contains(R.id.chipTierExpiredHistory)) {
                tier = ExpiryClassifier.TIER_EXPIRED;
            }
            ngoViewModel.setExpiryTierFilter(tier);
        });

        DialogUtil.setSafeOnClickListener(binding.btnFilters, v -> showFilterDialog());
    }

    private void requestLocationForDistances() {
        if (PermissionUtil.hasLocationPermission(requireContext())) {
            fetchNgoLocation();
        } else {
            locationPermissionLauncher.launch(PermissionUtil.LOCATION_PERMISSIONS);
        }
    }

    @SuppressLint("MissingPermission")
    private void fetchNgoLocation() {
        CancellationTokenSource cts = new CancellationTokenSource();
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.getToken())
                .addOnSuccessListener(location -> {
                    if (location != null && isAdded()) {
                        double lat = location.getLatitude();
                        double lng = location.getLongitude();
                        ngoViewModel.setUserLocation(lat, lng);
                        adapter.setUserLocation(lat, lng);
                    } else if (isAdded()) {
                        fallbackToLastLocation();
                    }
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) {
                        fallbackToLastLocation();
                    }
                });
    }

    @SuppressLint("MissingPermission")
    private void fallbackToLastLocation() {
        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(location -> {
                    if (location != null && isAdded()) {
                        double lat = location.getLatitude();
                        double lng = location.getLongitude();
                        ngoViewModel.setUserLocation(lat, lng);
                        adapter.setUserLocation(lat, lng);
                    }
                });
    }

    private void observeNearbyDonations() {
        ngoViewModel.getCommunityUsers().observe(getViewLifecycleOwner(), users -> {
            if (mapFragment != null && users != null) {
                mapFragment.updateCommunityUsers(users);
            }
        });

        ngoViewModel.getFilteredAvailableDonations().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.LOADING) {
                binding.swipeRefresh.setRefreshing(true);
            } else if (resource.status == Resource.Status.SUCCESS) {
                binding.swipeRefresh.setRefreshing(false);
                List<Donation> list = resource.data != null ? resource.data : Collections.emptyList();
                double[] coords = ngoViewModel.getUserLocation();
                adapter.setUserLocation(coords[0], coords[1]);
                adapter.submitList(list);
                binding.layoutEmptyState.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                if (mapFragment != null) {
                    mapFragment.setActiveCityFilter(ngoViewModel.getCurrentFilters().cityFilter);
                    mapFragment.updateDonations(list, coords[0], coords[1]);
                }
            } else if (resource.status == Resource.Status.ERROR) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        resource.message != null ? resource.message : getString(R.string.error_generic));
            }
        });
    }

    private void showFilterDialog() {
        DialogNgoFiltersBinding filterBinding = DialogNgoFiltersBinding.inflate(getLayoutInflater());
        NgoViewModel.FilterCriteria current = ngoViewModel.getCurrentFilters();

        // Pre-select Sort By
        if (current.sortBy == NgoViewModel.SORT_NEWEST) {
            filterBinding.chipSortNewest.setChecked(true);
        } else if (current.sortBy == NgoViewModel.SORT_HIGHEST_RATED) {
            filterBinding.chipSortHighestRated.setChecked(true);
        } else if (current.sortBy == NgoViewModel.SORT_EARLIEST_EXPIRY) {
            filterBinding.chipSortEarliestExpiry.setChecked(true);
        } else {
            filterBinding.chipSortNearest.setChecked(true);
        }

        // Pre-select Distance
        if (current.maxDistanceKm == 5.0) {
            filterBinding.chipDist5.setChecked(true);
        } else if (current.maxDistanceKm == 10.0) {
            filterBinding.chipDist10.setChecked(true);
        } else if (current.maxDistanceKm == 25.0) {
            filterBinding.chipDist25.setChecked(true);
        } else {
            filterBinding.chipDistAny.setChecked(true);
        }

        // Pre-select Food Type
        if (Constants.FOOD_TYPE_VEG.equals(current.foodType)) {
            filterBinding.chipTypeVeg.setChecked(true);
        } else if (Constants.FOOD_TYPE_NON_VEG.equals(current.foodType)) {
            filterBinding.chipTypeNonVeg.setChecked(true);
        } else {
            filterBinding.chipTypeAny.setChecked(true);
        }

        // Pre-select Expiry
        if (current.maxExpiryHours == 3) {
            filterBinding.chipExpiry3h.setChecked(true);
        } else if (current.maxExpiryHours == 6) {
            filterBinding.chipExpiry6h.setChecked(true);
        } else if (current.maxExpiryHours == 12) {
            filterBinding.chipExpiry12h.setChecked(true);
        } else {
            filterBinding.chipExpiryAny.setChecked(true);
        }

        // Populate City dropdown
        String allCities = getString(R.string.filter_city_all);
        String[] cityOptions = new String[MapUtil.INDIAN_CITIES.size() + 1];
        cityOptions[0] = allCities;
        for (int i = 0; i < MapUtil.INDIAN_CITIES.size(); i++) {
            String full = MapUtil.INDIAN_CITIES.get(i).name;
            int comma = full.indexOf(',');
            cityOptions[i + 1] = comma > 0 ? full.substring(0, comma).trim() : full;
        }
        ArrayAdapter<String> cityAdapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_list_item_1, cityOptions);
        filterBinding.actvFilterCity.setAdapter(cityAdapter);
        filterBinding.actvFilterCity.setText(
                current.cityFilter != null && !current.cityFilter.isEmpty()
                        ? current.cityFilter : allCities,
                false);

        // Populate Category dropdown
        String anyCategory = getString(R.string.hint_any_category);
        String[] catOptions = new String[Constants.FOOD_CATEGORIES.length + 1];
        catOptions[0] = anyCategory;
        System.arraycopy(Constants.FOOD_CATEGORIES, 0, catOptions, 1, Constants.FOOD_CATEGORIES.length);
        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_list_item_1, catOptions);
        filterBinding.actvFilterCategory.setAdapter(catAdapter);
        filterBinding.actvFilterCategory.setText(
                current.foodCategory != null && !current.foodCategory.isEmpty()
                        ? current.foodCategory : anyCategory,
                false);

        if (current.minAvailableQty > 0) {
            filterBinding.etMinQty.setText(String.valueOf(current.minAvailableQty));
        }
        filterBinding.chipNewlyAdded.setChecked(current.newlyAddedOnly);
        filterBinding.chipVerifiedOnly.setChecked(current.verifiedOnly);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.title_filter_donations)
                .setView(filterBinding.getRoot())
                .setNeutralButton(R.string.btn_clear_filters, (d, w) -> {
                    binding.chipTierAll.setChecked(true);
                    ngoViewModel.setFilters(new NgoViewModel.FilterCriteria(
                            0, "", "", 0, 0, false, false, false, NgoViewModel.SORT_NEAREST, "", ""));
                    updateFilterButtonStyle(false);
                })
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.btn_apply_filters, (d, w) -> {
                    int sortBy = NgoViewModel.SORT_NEAREST;
                    int sortId = filterBinding.chipGroupSortBy.getCheckedChipId();
                    if (sortId == R.id.chipSortNewest) sortBy = NgoViewModel.SORT_NEWEST;
                    else if (sortId == R.id.chipSortHighestRated) sortBy = NgoViewModel.SORT_HIGHEST_RATED;
                    else if (sortId == R.id.chipSortEarliestExpiry) sortBy = NgoViewModel.SORT_EARLIEST_EXPIRY;

                    double maxDist = 0;
                    int distId = filterBinding.chipGroupDistance.getCheckedChipId();
                    if (distId == R.id.chipDist5) maxDist = 5.0;
                    else if (distId == R.id.chipDist10) maxDist = 10.0;
                    else if (distId == R.id.chipDist25) maxDist = 25.0;

                    String foodType = "";
                    int typeId = filterBinding.chipGroupFoodType.getCheckedChipId();
                    if (typeId == R.id.chipTypeVeg) foodType = Constants.FOOD_TYPE_VEG;
                    else if (typeId == R.id.chipTypeNonVeg) foodType = Constants.FOOD_TYPE_NON_VEG;

                    int maxHours = 0;
                    int expId = filterBinding.chipGroupExpiry.getCheckedChipId();
                    if (expId == R.id.chipExpiry3h) maxHours = 3;
                    else if (expId == R.id.chipExpiry6h) maxHours = 6;
                    else if (expId == R.id.chipExpiry12h) maxHours = 12;

                    String selectedCat = filterBinding.actvFilterCategory.getText() != null
                            ? filterBinding.actvFilterCategory.getText().toString().trim() : "";
                    String categoryFilter = (selectedCat.isEmpty() || anyCategory.equals(selectedCat))
                            ? "" : selectedCat;

                    int minQty = 0;
                    if (filterBinding.etMinQty.getText() != null) {
                        String rawQty = filterBinding.etMinQty.getText().toString().trim();
                        if (!rawQty.isEmpty()) {
                            try {
                                minQty = Integer.parseInt(rawQty);
                            } catch (NumberFormatException ignored) {
                            }
                        }
                    }

                    String selectedCityRaw = filterBinding.actvFilterCity.getText() != null
                            ? filterBinding.actvFilterCity.getText().toString().trim() : "";
                    String cityFilter = (selectedCityRaw.isEmpty() || allCities.equals(selectedCityRaw))
                            ? "" : selectedCityRaw;

                    NgoViewModel.FilterCriteria criteria = new NgoViewModel.FilterCriteria(
                            maxDist,
                            foodType,
                            categoryFilter,
                            maxHours,
                            minQty,
                            false,
                            filterBinding.chipNewlyAdded.isChecked(),
                            filterBinding.chipVerifiedOnly.isChecked(),
                            sortBy,
                            cityFilter,
                            current.expiryTierFilter
                    );
                    ngoViewModel.setFilters(criteria);
                    updateFilterButtonStyle(criteria.hasActiveFilters() || sortBy != NgoViewModel.SORT_NEAREST);
                    if (mapFragment != null) {
                        mapFragment.setActiveCityFilter(cityFilter);
                    }
                })
                .show();
    }

    private void updateFilterButtonStyle(boolean active) {
        binding.btnFilters.setText(active ? getString(R.string.btn_filters) + " •" : getString(R.string.btn_filters));
    }

    private void openDonationDetail(Donation donation) {
        Intent intent = new Intent(requireContext(), NgoDonationDetailActivity.class);
        intent.putExtra(Constants.EXTRA_DONATION_ID, donation.getId());
        double[] coords = ngoViewModel.getUserLocation();
        intent.putExtra(Constants.EXTRA_LATITUDE, coords[0]);
        intent.putExtra(Constants.EXTRA_LONGITUDE, coords[1]);
        startActivity(intent);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
