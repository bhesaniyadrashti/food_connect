package com.foodconnect.app.fragments;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.foodconnect.app.R;
import com.foodconnect.app.databinding.FragmentNearbyDonationsMapBinding;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.ExpiryClassifier;
import com.foodconnect.app.utils.MapUtil;
import com.foodconnect.app.utils.PermissionUtil;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import android.graphics.drawable.Drawable;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Google Map fragment defaulting to India (never USA), displaying available food donations
 * (Veg, Non-Veg, Urgent) and nearby community participants (Donors, NGOs, Receivers),
 * with manual Indian city selection when location permission is denied.
 */
public class NearbyDonationsMapFragment extends Fragment implements OnMapReadyCallback {

    public interface OnDonationPreviewClickListener {
        void onDonationSelected(Donation donation);
    }

    public interface OnManualLocationListener {
        void onManualLocationSelected(double lat, double lng);
    }

    private static final float MAP_ZOOM = 13f;

    private FragmentNearbyDonationsMapBinding binding;
    private GoogleMap googleMap;
    private FusedLocationProviderClient fusedLocationClient;

    private final List<Donation> donationList = new ArrayList<>();
    private final List<User> communityUsers = new ArrayList<>();
    private double currentUserLat = 0.0;
    private double currentUserLng = 0.0;
    private boolean hasCenteredInitially = false;
    private Donation previewedDonation = null;
    private OnDonationPreviewClickListener previewClickListener;
    private OnManualLocationListener manualLocationListener;

    private BitmapDescriptor vegMarkerIcon;
    private BitmapDescriptor nonVegMarkerIcon;
    private BitmapDescriptor urgentMarkerIcon;
    private BitmapDescriptor expiringSoonMarkerIcon;
    private BitmapDescriptor criticalMarkerIcon;
    private BitmapDescriptor expiredMarkerIcon;
    private BitmapDescriptor userMarkerIcon;
    private String activeCityFilter = "";

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (PermissionUtil.hasLocationPermission(requireContext())) {
                    enableMyLocationAndCenter();
                } else {
                    centerIndiaFallback();
                    if (!PermissionUtil.shouldShowLocationRationale(requireActivity())) {
                        PermissionUtil.showSettingsRedirectDialog(
                                requireActivity(),
                                getString(R.string.permission_location_title),
                                getString(R.string.msg_location_permission_denied_manual)
                        );
                    } else if (binding != null) {
                        DialogUtil.showErrorSnackbar(
                                binding.getRoot(), getString(R.string.msg_location_permission_denied_manual));
                    }
                }
            });

    public void setOnDonationPreviewClickListener(OnDonationPreviewClickListener listener) {
        this.previewClickListener = listener;
    }

    public void setOnManualLocationListener(OnManualLocationListener listener) {
        this.manualLocationListener = listener;
    }

    public void updateDonations(List<Donation> donations, double userLat, double userLng) {
        donationList.clear();
        if (donations != null) {
            donationList.addAll(donations);
        }
        if (userLat != 0.0 || userLng != 0.0) {
            this.currentUserLat = userLat;
            this.currentUserLng = userLng;
        }
        if (previewedDonation != null) {
            boolean stillVisible = false;
            for (Donation d : donationList) {
                if (previewedDonation.getId() != null && previewedDonation.getId().equals(d.getId())) {
                    previewedDonation = d;
                    stillVisible = true;
                    break;
                }
            }
            if (!stillVisible) {
                hidePreviewCard();
            }
        }
        if (googleMap != null && isAdded()) {
            renderMapMarkers();
        }
    }

    public void setActiveCityFilter(String cityFilter) {
        String normalized = cityFilter != null ? cityFilter.trim() : "";
        boolean changed = !normalized.equalsIgnoreCase(activeCityFilter);
        activeCityFilter = normalized;
        if (changed && googleMap != null && isAdded()) {
            focusOnFilteredData();
        }
    }

    public void onMapViewShown() {
        if (googleMap != null && isAdded()) {
            renderMapMarkers();
            focusOnFilteredData();
        }
    }

    private void focusOnFilteredData() {
        if (googleMap == null) {
            return;
        }
        for (Donation d : donationList) {
            if (d.getLatitude() != 0.0 || d.getLongitude() != 0.0) {
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(
                        new LatLng(d.getLatitude(), d.getLongitude()), MapUtil.CITY_FOCUS_ZOOM));
                return;
            }
        }
        if (!activeCityFilter.isEmpty()) {
            for (MapUtil.CityPreset preset : MapUtil.INDIAN_CITIES) {
                if (preset.name.toLowerCase(Locale.getDefault())
                        .contains(activeCityFilter.toLowerCase(Locale.getDefault()))) {
                    googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(
                            new LatLng(preset.lat, preset.lng), MapUtil.CITY_FOCUS_ZOOM));
                    return;
                }
            }
        }
        if (currentUserLat != 0.0 || currentUserLng != 0.0) {
            googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(
                    new LatLng(currentUserLat, currentUserLng), MAP_ZOOM));
        }
    }

    public void updateCommunityUsers(List<User> users) {
        communityUsers.clear();
        if (users != null) {
            communityUsers.addAll(users);
        }
        if (googleMap != null && isAdded()) {
            renderMapMarkers();
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentNearbyDonationsMapBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        SupportMapFragment mapFragment = (SupportMapFragment)
                getChildFragmentManager().findFragmentById(R.id.nearbyMapFragment);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        DialogUtil.setSafeOnClickListener(binding.fabRecenterMap, v -> {
            hasCenteredInitially = false;
            requestLocationOrCenter();
        });
        DialogUtil.setSafeOnClickListener(binding.btnSelectCityMap, v -> showCityPickerDialog());
        binding.btnClosePreview.setOnClickListener(v -> hidePreviewCard());
        DialogUtil.setSafeOnClickListener(binding.btnPreviewNavigate, v -> {
            if (previewedDonation != null) {
                MapUtil.openGoogleMapsNavigation(
                        requireContext(),
                        previewedDonation.getLatitude(),
                        previewedDonation.getLongitude()
                );
            }
        });
        DialogUtil.setSafeOnClickListener(binding.btnPreviewDetails, v -> {
            if (previewedDonation != null && previewClickListener != null) {
                previewClickListener.onDonationSelected(previewedDonation);
            }
        });
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        this.googleMap = map;
        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.getUiSettings().setMyLocationButtonEnabled(false);

        // Immediately start centered on India rather than Google's default North America view
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(
                MapUtil.getIndiaCenter(), MapUtil.INDIA_OVERVIEW_ZOOM));

        vegMarkerIcon = MapUtil.bitmapDescriptorFromVector(requireContext(), R.drawable.ic_marker_veg);
        nonVegMarkerIcon = MapUtil.bitmapDescriptorFromVector(requireContext(), R.drawable.ic_marker_non_veg);
        urgentMarkerIcon = MapUtil.bitmapDescriptorFromVector(requireContext(), R.drawable.ic_marker_urgent);
        expiringSoonMarkerIcon = MapUtil.bitmapDescriptorFromVector(requireContext(), R.drawable.ic_marker_expiring_soon);
        criticalMarkerIcon = MapUtil.bitmapDescriptorFromVector(requireContext(), R.drawable.ic_marker_critical);
        expiredMarkerIcon = MapUtil.bitmapDescriptorFromVector(requireContext(), R.drawable.ic_marker_expired);
        userMarkerIcon = MapUtil.bitmapDescriptorFromVector(requireContext(), R.drawable.ic_marker_user);

        googleMap.setOnMarkerClickListener(marker -> {
            Object tag = marker.getTag();
            if (tag instanceof Donation) {
                showPreviewCard((Donation) tag);
                return true;
            }
            // User/community marker opens standard InfoWindow
            return false;
        });

        googleMap.setOnMapClickListener(latLng -> hidePreviewCard());

        requestLocationOrCenter();
        renderMapMarkers();
    }

    private void showCityPickerDialog() {
        String[] cityNames = new String[MapUtil.INDIAN_CITIES.size()];
        for (int i = 0; i < MapUtil.INDIAN_CITIES.size(); i++) {
            cityNames[i] = MapUtil.INDIAN_CITIES.get(i).name;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.title_select_city)
                .setItems(cityNames, (dialog, which) -> {
                    MapUtil.CityPreset city = MapUtil.INDIAN_CITIES.get(which);
                    currentUserLat = city.lat;
                    currentUserLng = city.lng;
                    hasCenteredInitially = false;
                    centerCamera(city.lat, city.lng, MapUtil.CITY_FOCUS_ZOOM);
                    if (manualLocationListener != null) {
                        manualLocationListener.onManualLocationSelected(city.lat, city.lng);
                    }
                    if (previewedDonation != null) {
                        showPreviewCard(previewedDonation);
                    }
                })
                .show();
    }

    private void requestLocationOrCenter() {
        if (!isAdded()) {
            return;
        }
        if (PermissionUtil.hasLocationPermission(requireContext())) {
            enableMyLocationAndCenter();
        } else {
            locationPermissionLauncher.launch(PermissionUtil.LOCATION_PERMISSIONS);
        }
    }

    @SuppressLint("MissingPermission")
    private void enableMyLocationAndCenter() {
        if (googleMap != null) {
            googleMap.setMyLocationEnabled(true);
        }
        if (currentUserLat != 0.0 || currentUserLng != 0.0) {
            centerCamera(currentUserLat, currentUserLng, MAP_ZOOM);
            return;
        }
        CancellationTokenSource cts = new CancellationTokenSource();
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.getToken())
                .addOnSuccessListener(location -> {
                    if (location != null && isAdded()) {
                        applyResolvedLocation(location.getLatitude(), location.getLongitude());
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
                .addOnSuccessListener(loc -> {
                    if (loc != null && isAdded()) {
                        applyResolvedLocation(loc.getLatitude(), loc.getLongitude());
                    } else if (isAdded()) {
                        centerIndiaFallback();
                    }
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) {
                        centerIndiaFallback();
                    }
                });
    }

    private void applyResolvedLocation(double lat, double lng) {
        currentUserLat = lat;
        currentUserLng = lng;
        centerCamera(lat, lng, MAP_ZOOM);
        if (manualLocationListener != null) {
            manualLocationListener.onManualLocationSelected(lat, lng);
        }
        if (previewedDonation != null) {
            showPreviewCard(previewedDonation);
        }
    }

    private void centerIndiaFallback() {
        if (googleMap == null || hasCenteredInitially) {
            return;
        }
        for (Donation d : donationList) {
            if (d.getLatitude() != 0.0 || d.getLongitude() != 0.0) {
                centerCamera(d.getLatitude(), d.getLongitude(), MapUtil.CITY_FOCUS_ZOOM);
                return;
            }
        }
        centerCamera(MapUtil.INDIA_CENTER_LAT, MapUtil.INDIA_CENTER_LNG, MapUtil.INDIA_OVERVIEW_ZOOM);
    }

    private void centerCamera(double lat, double lng, float zoom) {
        if (googleMap != null && !hasCenteredInitially) {
            hasCenteredInitially = true;
            googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(lat, lng), zoom));
        }
    }

    private void renderMapMarkers() {
        if (googleMap == null || !isAdded()) {
            return;
        }
        googleMap.clear();

        for (User u : communityUsers) {
            if ((u.getLatitude() == 0.0 && u.getLongitude() == 0.0) || u.isBlocked()) {
                continue;
            }
            if (Constants.ROLE_ADMIN.equals(u.getRole())) {
                continue;
            }
            if (!activeCityFilter.isEmpty()) {
                String cNorm = activeCityFilter.toLowerCase(Locale.getDefault());
                String uCity = u.getCity() != null ? u.getCity().toLowerCase(Locale.getDefault()) : "";
                String uAddr = u.getEffectiveAddress().toLowerCase(Locale.getDefault());
                if (!uCity.contains(cNorm) && !uAddr.contains(cNorm)) {
                    continue;
                }
            }
            String roleTag = u.getRole() != null ? u.getRole() : "";
            Marker userMarker = googleMap.addMarker(new MarkerOptions()
                    .position(new LatLng(u.getLatitude(), u.getLongitude()))
                    .title(u.getDisplayIdentity() + " (" + roleTag + ")")
                    .snippet(u.getEffectiveAddress())
                    .icon(userMarkerIcon));
            if (userMarker != null) {
                userMarker.setTag(u);
            }
        }

        long nowMs = System.currentTimeMillis();
        for (Donation d : donationList) {
            if (d.getLatitude() == 0.0 && d.getLongitude() == 0.0) {
                continue;
            }
            String tier = ExpiryClassifier.classify(d, nowMs);
            BitmapDescriptor icon;
            if (ExpiryClassifier.TIER_EXPIRED.equals(tier)) {
                icon = expiredMarkerIcon;
            } else if (ExpiryClassifier.TIER_CRITICAL.equals(tier)) {
                icon = criticalMarkerIcon;
            } else if (ExpiryClassifier.TIER_URGENT.equals(tier)) {
                icon = urgentMarkerIcon;
            } else if (ExpiryClassifier.TIER_EXPIRING_SOON.equals(tier)) {
                icon = expiringSoonMarkerIcon;
            } else {
                icon = Constants.FOOD_TYPE_NON_VEG.equals(d.getFoodType())
                        ? nonVegMarkerIcon
                        : vegMarkerIcon;
            }

            Marker marker = googleMap.addMarker(new MarkerOptions()
                    .position(new LatLng(d.getLatitude(), d.getLongitude()))
                    .title(d.getTitle())
                    .icon(icon));
            if (marker != null) {
                marker.setTag(d);
            }
        }
    }

    private void showPreviewCard(Donation donation) {
        previewedDonation = donation;
        binding.cardDonationPreview.setVisibility(View.VISIBLE);
        binding.tvPreviewTitle.setText(donation.getTitle());

        long nowMs = System.currentTimeMillis();
        String tier = ExpiryClassifier.classify(donation, nowMs);
        String tierLabel = ExpiryClassifier.getTierDisplayLabel(tier);
        binding.tvPreviewTierBadge.setText(tierLabel);
        int tierColorRes;
        if (ExpiryClassifier.TIER_CRITICAL.equals(tier)) {
            tierColorRes = R.color.md_theme_error;
        } else if (ExpiryClassifier.TIER_URGENT.equals(tier) || ExpiryClassifier.TIER_EXPIRING_SOON.equals(tier)) {
            tierColorRes = R.color.md_theme_tertiary;
        } else if (ExpiryClassifier.TIER_EXPIRED.equals(tier)) {
            tierColorRes = R.color.status_expired;
        } else {
            tierColorRes = R.color.md_theme_primary;
        }
        Drawable pillBg = binding.tvPreviewTierBadge.getBackground();
        if (pillBg != null) {
            Drawable wrapped = DrawableCompat.wrap(pillBg.mutate());
            DrawableCompat.setTint(wrapped, ContextCompat.getColor(requireContext(), tierColorRes));
            binding.tvPreviewTierBadge.setBackground(wrapped);
        }

        int available = donation.getEffectiveAvailableQuantity();
        String remaining = ExpiryClassifier.getRemainingTimeLabel(donation.getExpiryTime(), nowMs);
        binding.tvPreviewMeta.setText(String.format(
                Locale.getDefault(),
                "%s • %s • %d %s left • %s",
                donation.getEffectiveCategory(),
                donation.getFoodType(),
                available,
                donation.getEffectiveUnit(),
                remaining
        ));

        String donorName = donation.getDonorDisplayName() != null && !donation.getDonorDisplayName().isEmpty()
                ? donation.getDonorDisplayName() : "Donor";
        binding.tvPreviewDonor.setText(String.format(
                Locale.getDefault(),
                "%s  •  Status: %s",
                donorName,
                ExpiryClassifier.TIER_EXPIRED.equals(tier) ? "Expired (History Only)" : donation.getStatus()
        ));

        double distKm = MapUtil.calculateDistanceKm(
                currentUserLat, currentUserLng,
                donation.getLatitude(), donation.getLongitude()
        );
        String distText = MapUtil.formatDistance(distKm);
        String cityPrefix = (donation.getCity() != null && !donation.getCity().isEmpty())
                ? donation.getCity() + " — " : "";
        binding.tvPreviewDistance.setText(distText.isEmpty()
                ? (cityPrefix + donation.getAddress())
                : (distText + " • " + cityPrefix + donation.getAddress()));

        binding.btnPreviewDetails.setText(ExpiryClassifier.TIER_EXPIRED.equals(tier)
                ? R.string.btn_view_details
                : R.string.btn_view_details);

        String imageUrl = donation.getImageUrl();
        Glide.with(this)
                .load(imageUrl != null && !imageUrl.isEmpty() ? imageUrl : null)
                .placeholder(R.drawable.bg_food_placeholder)
                .fallback(R.drawable.bg_food_placeholder)
                .error(R.drawable.bg_food_placeholder)
                .centerCrop()
                .into(binding.ivPreviewPhoto);
    }

    private void hidePreviewCard() {
        previewedDonation = null;
        if (binding != null) {
            binding.cardDonationPreview.setVisibility(View.GONE);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
