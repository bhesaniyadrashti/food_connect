package com.foodconnect.app.activities;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ActivityMapPickerBinding;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.MapUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.PermissionUtil;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Locale;

/**
 * Interactive map picker defaulting to India (never USA), using device GPS when granted,
 * supporting Indian city quick selection, address search, marker drag, and manual selection
 * when location permission is denied.
 */
public class MapPickerActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final String STATE_LAT = "state_picker_lat";
    private static final String STATE_LNG = "state_picker_lng";
    private static final String STATE_ADDR = "state_picker_addr";
    private static final float DEFAULT_ZOOM = 16f;

    private ActivityMapPickerBinding binding;
    private GoogleMap googleMap;
    private Marker activeMarker;
    private FusedLocationProviderClient fusedLocationClient;

    private double selectedLat = 0.0;
    private double selectedLng = 0.0;
    private String selectedAddress = "";

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (PermissionUtil.hasLocationPermission(this)) {
                    enableMyLocationAndCenter();
                } else {
                    showIndiaOverviewIfUnset();
                    if (!PermissionUtil.shouldShowLocationRationale(this)) {
                        PermissionUtil.showSettingsRedirectDialog(
                                this,
                                getString(R.string.permission_location_title),
                                getString(R.string.msg_location_permission_denied_manual)
                        );
                    } else {
                        DialogUtil.showErrorSnackbar(
                                binding.getRoot(), getString(R.string.msg_location_permission_denied_manual));
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMapPickerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        binding.toolbar.setNavigationOnClickListener(v -> finish());

        if (savedInstanceState != null) {
            selectedLat = savedInstanceState.getDouble(STATE_LAT, 0.0);
            selectedLng = savedInstanceState.getDouble(STATE_LNG, 0.0);
            selectedAddress = savedInstanceState.getString(STATE_ADDR, "");
        } else {
            selectedLat = getIntent().getDoubleExtra(Constants.EXTRA_LATITUDE, 0.0);
            selectedLng = getIntent().getDoubleExtra(Constants.EXTRA_LONGITUDE, 0.0);
            String passedAddr = getIntent().getStringExtra(Constants.EXTRA_ADDRESS);
            if (passedAddr != null) {
                selectedAddress = passedAddr;
            }
        }

        SupportMapFragment mapFragment = (SupportMapFragment)
                getSupportFragmentManager().findFragmentById(R.id.mapFragment);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        setupListeners();
    }

    private void setupListeners() {
        DialogUtil.setSafeOnClickListener(binding.fabMyLocation, v -> requestLocationPermissionOrCenter());
        DialogUtil.setSafeOnClickListener(binding.btnSearchAddress, v -> performAddressSearch());
        DialogUtil.setSafeOnClickListener(binding.btnSelectCity, v -> showCityPickerDialog());
        binding.etSearchAddress.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performAddressSearch();
                return true;
            }
            return false;
        });
        DialogUtil.setSafeOnClickListener(binding.btnConfirmLocation, v -> confirmAndReturn());
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        this.googleMap = map;
        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.getUiSettings().setMyLocationButtonEnabled(false);

        // Immediately focus on India region so the map never flashes the USA
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(
                MapUtil.getIndiaCenter(), MapUtil.INDIA_OVERVIEW_ZOOM));

        googleMap.setOnMapClickListener(latLng -> placeOrMoveMarker(latLng, true));
        googleMap.setOnMarkerDragListener(new GoogleMap.OnMarkerDragListener() {
            @Override
            public void onMarkerDragStart(@NonNull Marker marker) {
            }

            @Override
            public void onMarkerDrag(@NonNull Marker marker) {
            }

            @Override
            public void onMarkerDragEnd(@NonNull Marker marker) {
                updateCoordinatesAndReverseGeocode(marker.getPosition());
            }
        });

        if (selectedLat != 0.0 || selectedLng != 0.0) {
            placeOrMoveMarker(new LatLng(selectedLat, selectedLng), selectedAddress.isEmpty());
            if (!selectedAddress.isEmpty()) {
                updateAddressDisplay();
            }
        } else {
            requestLocationPermissionOrCenter();
        }
    }

    private void showIndiaOverviewIfUnset() {
        if (googleMap != null && selectedLat == 0.0 && selectedLng == 0.0) {
            googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(
                    MapUtil.getIndiaCenter(), MapUtil.INDIA_OVERVIEW_ZOOM));
        }
    }

    private void showCityPickerDialog() {
        String[] cityNames = new String[MapUtil.INDIAN_CITIES.size()];
        for (int i = 0; i < MapUtil.INDIAN_CITIES.size(); i++) {
            cityNames[i] = MapUtil.INDIAN_CITIES.get(i).name;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.title_select_city)
                .setItems(cityNames, (dialog, which) -> {
                    MapUtil.CityPreset city = MapUtil.INDIAN_CITIES.get(which);
                    selectedAddress = city.name;
                    placeOrMoveMarker(new LatLng(city.lat, city.lng), true);
                    if (googleMap != null) {
                        googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(
                                new LatLng(city.lat, city.lng), MapUtil.CITY_FOCUS_ZOOM));
                    }
                })
                .show();
    }

    private void requestLocationPermissionOrCenter() {
        if (PermissionUtil.hasLocationPermission(this)) {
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
        CancellationTokenSource cts = new CancellationTokenSource();
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.getToken())
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        LatLng current = new LatLng(location.getLatitude(), location.getLongitude());
                        placeOrMoveMarker(current, true);
                    } else {
                        fallbackToLastLocation();
                    }
                })
                .addOnFailureListener(e -> fallbackToLastLocation());
    }

    @SuppressLint("MissingPermission")
    private void fallbackToLastLocation() {
        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(lastLoc -> {
                    if (lastLoc != null) {
                        LatLng current = new LatLng(lastLoc.getLatitude(), lastLoc.getLongitude());
                        placeOrMoveMarker(current, true);
                    } else {
                        showIndiaOverviewIfUnset();
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.msg_no_gps_manual));
                    }
                })
                .addOnFailureListener(e -> {
                    showIndiaOverviewIfUnset();
                    DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.msg_no_gps_manual));
                });
    }

    private void performAddressSearch() {
        String query = binding.etSearchAddress.getText() == null
                ? "" : binding.etSearchAddress.getText().toString().trim();
        if (query.isEmpty()) {
            return;
        }
        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }
        MapUtil.searchAddress(this, query, new MapUtil.ForwardGeocodeCallback() {
            @Override
            public void onResult(double lat, double lng, String formattedAddress) {
                selectedAddress = formattedAddress;
                placeOrMoveMarker(new LatLng(lat, lng), formattedAddress.isEmpty());
                if (!formattedAddress.isEmpty()) {
                    updateAddressDisplay();
                }
            }

            @Override
            public void onNotFound() {
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.msg_address_not_found));
            }
        });
    }

    private void placeOrMoveMarker(LatLng latLng, boolean fetchAddress) {
        if (googleMap == null) {
            return;
        }
        if (activeMarker == null) {
            activeMarker = googleMap.addMarker(new MarkerOptions()
                    .position(latLng)
                    .draggable(true)
                    .title(getString(R.string.title_pick_location)));
        } else {
            activeMarker.setPosition(latLng);
        }
        googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, DEFAULT_ZOOM));

        selectedLat = latLng.latitude;
        selectedLng = latLng.longitude;
        if (fetchAddress) {
            updateCoordinatesAndReverseGeocode(latLng);
        } else {
            updateAddressDisplay();
        }
    }

    private void updateCoordinatesAndReverseGeocode(LatLng latLng) {
        selectedLat = latLng.latitude;
        selectedLng = latLng.longitude;
        binding.tvResolvedAddress.setText(R.string.msg_fetching_address);
        binding.tvResolvedCoords.setText(String.format(Locale.US, "%.5f, %.5f", selectedLat, selectedLng));

        MapUtil.reverseGeocode(this, selectedLat, selectedLng, addressLine -> {
            if (addressLine != null && !addressLine.isEmpty()) {
                selectedAddress = addressLine;
            }
            updateAddressDisplay();
        });
    }

    private void updateAddressDisplay() {
        binding.tvResolvedAddress.setText(selectedAddress.isEmpty()
                ? String.format(Locale.US, "%.5f, %.5f", selectedLat, selectedLng)
                : selectedAddress);
        binding.tvResolvedCoords.setText(String.format(Locale.US, "%.5f, %.5f", selectedLat, selectedLng));
    }

    private void confirmAndReturn() {
        if (selectedLat == 0.0 && selectedLng == 0.0) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.msg_pick_location_first));
            return;
        }
        Intent result = new Intent();
        result.putExtra(Constants.EXTRA_LATITUDE, selectedLat);
        result.putExtra(Constants.EXTRA_LONGITUDE, selectedLng);
        result.putExtra(Constants.EXTRA_ADDRESS, selectedAddress);
        setResult(RESULT_OK, result);
        finish();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putDouble(STATE_LAT, selectedLat);
        outState.putDouble(STATE_LNG, selectedLng);
        outState.putString(STATE_ADDR, selectedAddress);
    }
}
