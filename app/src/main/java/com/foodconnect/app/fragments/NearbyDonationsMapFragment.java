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
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.MapUtil;
import com.foodconnect.app.utils.PermissionUtil;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Google Map fragment displaying nearby Available food donations with custom Veg/Non-Veg markers,
 * distance calculation, interactive preview card, and turn-by-turn Google Maps navigation.
 */
public class NearbyDonationsMapFragment extends Fragment implements OnMapReadyCallback {

    public interface OnDonationPreviewClickListener {
        void onDonationSelected(Donation donation);
    }

    private static final float MAP_ZOOM = 13f;

    private FragmentNearbyDonationsMapBinding binding;
    private GoogleMap googleMap;
    private FusedLocationProviderClient fusedLocationClient;

    private final List<Donation> donationList = new ArrayList<>();
    private double currentUserLat = 0.0;
    private double currentUserLng = 0.0;
    private boolean hasCenteredInitially = false;
    private Donation previewedDonation = null;
    private OnDonationPreviewClickListener previewClickListener;

    private BitmapDescriptor vegMarkerIcon;
    private BitmapDescriptor nonVegMarkerIcon;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (PermissionUtil.hasLocationPermission(requireContext())) {
                    enableMyLocationAndCenter();
                } else if (!PermissionUtil.shouldShowLocationRationale(requireActivity())) {
                    PermissionUtil.showSettingsRedirectDialog(
                            requireActivity(),
                            getString(R.string.permission_location_title),
                            getString(R.string.permission_location_rationale)
                    );
                } else {
                    DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.permission_location_rationale));
                }
            });

    public void setOnDonationPreviewClickListener(OnDonationPreviewClickListener listener) {
        this.previewClickListener = listener;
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
        if (googleMap != null && isAdded()) {
            renderDonationMarkers();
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

        vegMarkerIcon = MapUtil.bitmapDescriptorFromVector(requireContext(), R.drawable.ic_marker_veg);
        nonVegMarkerIcon = MapUtil.bitmapDescriptorFromVector(requireContext(), R.drawable.ic_marker_non_veg);

        googleMap.setOnMarkerClickListener(marker -> {
            Object tag = marker.getTag();
            if (tag instanceof Donation) {
                showPreviewCard((Donation) tag);
                return true;
            }
            return false;
        });

        googleMap.setOnMapClickListener(latLng -> hidePreviewCard());

        requestLocationOrCenter();
        renderDonationMarkers();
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
            centerCamera(currentUserLat, currentUserLng);
            return;
        }
        CancellationTokenSource cts = new CancellationTokenSource();
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.getToken())
                .addOnSuccessListener(location -> {
                    if (location != null && isAdded()) {
                        currentUserLat = location.getLatitude();
                        currentUserLng = location.getLongitude();
                        centerCamera(currentUserLat, currentUserLng);
                        if (previewedDonation != null) {
                            showPreviewCard(previewedDonation);
                        }
                    }
                });
    }

    private void centerCamera(double lat, double lng) {
        if (googleMap != null && !hasCenteredInitially) {
            hasCenteredInitially = true;
            googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(lat, lng), MAP_ZOOM));
        }
    }

    private void renderDonationMarkers() {
        if (googleMap == null || !isAdded()) {
            return;
        }
        googleMap.clear();
        for (Donation d : donationList) {
            if (d.getLatitude() == 0.0 && d.getLongitude() == 0.0) {
                continue;
            }
            BitmapDescriptor icon = Constants.FOOD_TYPE_NON_VEG.equals(d.getFoodType())
                    ? nonVegMarkerIcon
                    : vegMarkerIcon;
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

        String remaining = DateUtil.getRemainingTimeLabel(donation.getExpiryTime());
        binding.tvPreviewMeta.setText(String.format(
                Locale.getDefault(),
                "%s  •  %s  •  %s",
                donation.getFoodType(),
                getString(R.string.label_serves_format, donation.getQuantity()),
                remaining
        ));

        double distKm = MapUtil.calculateDistanceKm(
                currentUserLat, currentUserLng,
                donation.getLatitude(), donation.getLongitude()
        );
        String distText = MapUtil.formatDistance(distKm);
        binding.tvPreviewDistance.setText(distText.isEmpty() ? donation.getAddress() : distText);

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
