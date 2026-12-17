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

import java.util.Locale;

/**
 * Interactive map picker allowing users to tap, drag a marker, search an address,
 * or center on GPS, then reverse-geocode and return the selected coordinates & address.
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
                } else if (!PermissionUtil.shouldShowLocationRationale(this)) {
                    PermissionUtil.showSettingsRedirectDialog(
                            this,
                            getString(R.string.permission_location_title),
                            getString(R.string.permission_location_rationale)
                    );
                } else {
                    DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.permission_location_rationale));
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
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.msg_location_fetch_failed));
                    }
                })
                .addOnFailureListener(e ->
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.msg_location_fetch_failed)));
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
            selectedAddress = addressLine != null ? addressLine : "";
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
