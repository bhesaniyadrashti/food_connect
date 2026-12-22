package com.foodconnect.app.activities;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ActivityAddEditDonationBinding;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.ImageFileUtil;
import com.foodconnect.app.utils.MapUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.PermissionUtil;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.utils.Validator;
import com.foodconnect.app.viewmodels.DonorViewModel;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import com.google.firebase.Timestamp;

import java.io.IOException;
import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;

/**
 * Form screen allowing Donors to create a new food donation or edit an existing Available donation.
 */
public class AddEditDonationActivity extends AppCompatActivity {

    private static final String STATE_IMAGE_URI = "state_image_uri";
    private static final String STATE_CAMERA_URI = "state_camera_uri";
    private static final String STATE_EXISTING_URL = "state_existing_url";
    private static final String STATE_PACKED_MS = "state_packed_ms";
    private static final String STATE_EXPIRY_MS = "state_expiry_ms";
    private static final String STATE_DEADLINE_MS = "state_deadline_ms";
    private static final String STATE_LAT = "state_lat";
    private static final String STATE_LNG = "state_lng";

    private ActivityAddEditDonationBinding binding;
    private DonorViewModel donorViewModel;
    private FusedLocationProviderClient fusedLocationClient;
    private AlertDialog loadingDialog;

    private String editDonationId = null;
    private Donation existingDonation = null;
    private String existingImageUrl = null;
    private Uri selectedImageUri = null;
    private Uri pendingCameraUri = null;
    private long packedTimeMs = 0L;
    private long expiryTimeMs = 0L;
    private long pickupDeadlineMs = 0L;
    private double latitude = 0.0;
    private double longitude = 0.0;
    private String resolvedCity = "";
    private boolean isSubmitting = false;

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    onPhotoSelected(uri);
                }
            });

    private final ActivityResultLauncher<Uri> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && pendingCameraUri != null) {
                    onPhotoSelected(pendingCameraUri);
                }
            });

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (Boolean.TRUE.equals(granted)) {
                    launchCamera();
                } else if (!PermissionUtil.shouldShowCameraRationale(this)) {
                    PermissionUtil.showSettingsRedirectDialog(
                            this,
                            getString(R.string.permission_camera_title),
                            getString(R.string.permission_camera_rationale)
                    );
                } else {
                    DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_permission_denied));
                }
            });

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (PermissionUtil.hasLocationPermission(this)) {
                    fetchCurrentLocation();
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

    private final ActivityResultLauncher<Intent> mapPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Intent data = result.getData();
                    latitude = data.getDoubleExtra(Constants.EXTRA_LATITUDE, 0.0);
                    longitude = data.getDoubleExtra(Constants.EXTRA_LONGITUDE, 0.0);
                    String pickedAddr = data.getStringExtra(Constants.EXTRA_ADDRESS);
                    if (pickedAddr != null && !pickedAddr.isEmpty()) {
                        binding.etAddress.setText(pickedAddr);
                        binding.tilAddress.setError(null);
                    }
                    if (latitude != 0.0 || longitude != 0.0) {
                        MapUtil.reverseGeocodeWithCity(this, latitude, longitude, (addr, city) -> {
                            if (city != null && !city.isEmpty()) {
                                resolvedCity = city;
                            }
                        });
                    }
                    updateCoordsDisplay();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAddEditDonationBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        donorViewModel = new ViewModelProvider(this).get(DonorViewModel.class);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        loadingDialog = DialogUtil.createLoadingDialog(this, getString(R.string.loading_please_wait));

        editDonationId = getIntent().getStringExtra(Constants.EXTRA_DONATION_ID);
        boolean isEditMode = editDonationId != null && !editDonationId.isEmpty();

        binding.toolbar.setTitle(isEditMode ? R.string.title_edit_donation : R.string.title_add_donation);
        binding.btnSubmitDonation.setText(isEditMode ? R.string.btn_update_donation : R.string.btn_post_donation);
        binding.toolbar.setNavigationOnClickListener(v -> finish());

        setupDropdowns();

        if (savedInstanceState != null) {
            restoreState(savedInstanceState);
        } else if (isEditMode) {
            loadDonationForEdit(editDonationId);
        }

        setupListeners();
    }

    private void setupDropdowns() {
        ArrayAdapter<String> categoryAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_list_item_1, Constants.FOOD_CATEGORIES);
        binding.actvFoodCategory.setAdapter(categoryAdapter);
        binding.actvFoodCategory.setText(Constants.FOOD_CATEGORIES[0], false);

        ArrayAdapter<String> unitAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_list_item_1, Constants.QUANTITY_UNITS);
        binding.actvUnit.setAdapter(unitAdapter);
        binding.actvUnit.setText(Constants.QUANTITY_UNITS[4], false);
    }

    private void restoreState(Bundle savedInstanceState) {
        selectedImageUri = ImageFileUtil.getParcelableUri(savedInstanceState, STATE_IMAGE_URI);
        pendingCameraUri = ImageFileUtil.getParcelableUri(savedInstanceState, STATE_CAMERA_URI);
        existingImageUrl = savedInstanceState.getString(STATE_EXISTING_URL);
        packedTimeMs = savedInstanceState.getLong(STATE_PACKED_MS, 0L);
        expiryTimeMs = savedInstanceState.getLong(STATE_EXPIRY_MS, 0L);
        pickupDeadlineMs = savedInstanceState.getLong(STATE_DEADLINE_MS, 0L);
        latitude = savedInstanceState.getDouble(STATE_LAT, 0.0);
        longitude = savedInstanceState.getDouble(STATE_LNG, 0.0);

        if (selectedImageUri != null) {
            onPhotoSelected(selectedImageUri);
        } else if (existingImageUrl != null && !existingImageUrl.isEmpty()) {
            showRemotePhoto(existingImageUrl);
        }
        if (packedTimeMs > 0L) {
            binding.btnPackedTime.setText(DateUtil.formatMillis(packedTimeMs));
        }
        if (expiryTimeMs > 0L) {
            binding.btnExpiryTime.setText(DateUtil.formatMillis(expiryTimeMs));
        }
        if (pickupDeadlineMs > 0L) {
            binding.btnPickupDeadline.setText(DateUtil.formatMillis(pickupDeadlineMs));
        }
        updateCoordsDisplay();
    }

    private void setupListeners() {
        DialogUtil.clearErrorOnType(binding.tilTitle, binding.etTitle);
        DialogUtil.clearErrorOnType(binding.tilDescription, binding.etDescription);
        DialogUtil.clearErrorOnType(binding.tilQuantity, binding.etQuantity);
        DialogUtil.clearErrorOnType(binding.tilAddress, binding.etAddress);

        DialogUtil.setSafeOnClickListener(binding.layoutUploadPhoto, v -> showImageSourcePicker());
        DialogUtil.setSafeOnClickListener(binding.btnPackedTime, v -> pickDateTime(0));
        DialogUtil.setSafeOnClickListener(binding.btnExpiryTime, v -> pickDateTime(1));
        DialogUtil.setSafeOnClickListener(binding.btnPickupDeadline, v -> pickDateTime(2));
        DialogUtil.setSafeOnClickListener(binding.btnUseCurrentLocation, v -> requestLocationAndFetch());
        DialogUtil.setSafeOnClickListener(binding.btnPickOnMap, v -> openMapPicker());
        DialogUtil.setSafeOnClickListener(binding.btnSubmitDonation, v -> attemptSubmit());
    }

    private void loadDonationForEdit(String donationId) {
        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }
        donorViewModel.getDonationById(donationId).observe(this, res -> {
            if (res.status == Resource.Status.LOADING) {
                showLoading(true, getString(R.string.loading_please_wait));
            } else if (res.status == Resource.Status.SUCCESS && res.data != null) {
                showLoading(false, null);
                populateEditForm(res.data);
            } else if (res.status == Resource.Status.ERROR) {
                showLoading(false, null);
                Toast.makeText(this,
                        res.message != null ? res.message : getString(R.string.error_generic),
                        Toast.LENGTH_LONG).show();
                finish();
            }
        });
    }

    private void populateEditForm(Donation donation) {
        existingDonation = donation;
        existingImageUrl = donation.getImageUrl();

        binding.etTitle.setText(donation.getTitle());
        binding.etDescription.setText(donation.getDescription());
        binding.etQuantity.setText(String.valueOf(donation.getEffectiveTotalQuantity()));
        binding.etAddress.setText(donation.getAddress());
        binding.actvFoodCategory.setText(donation.getEffectiveCategory(), false);
        binding.actvUnit.setText(donation.getEffectiveUnit(), false);
        resolvedCity = donation.getCity() != null ? donation.getCity() : "";

        if (Constants.FOOD_TYPE_NON_VEG.equals(donation.getFoodType())) {
            binding.chipNonVeg.setChecked(true);
        } else {
            binding.chipVeg.setChecked(true);
        }

        if (donation.getPackedTime() != null) {
            packedTimeMs = donation.getPackedTime().toDate().getTime();
            binding.btnPackedTime.setText(DateUtil.formatMillis(packedTimeMs));
        }
        if (donation.getExpiryTime() != null) {
            expiryTimeMs = donation.getExpiryTime().toDate().getTime();
            binding.btnExpiryTime.setText(DateUtil.formatMillis(expiryTimeMs));
        }
        if (donation.getPickupDeadline() != null) {
            pickupDeadlineMs = donation.getPickupDeadline().toDate().getTime();
            binding.btnPickupDeadline.setText(DateUtil.formatMillis(pickupDeadlineMs));
        }
        binding.switchMarkUrgent.setChecked(donation.isUrgent());

        latitude = donation.getLatitude();
        longitude = donation.getLongitude();
        updateCoordsDisplay();

        if (existingImageUrl != null && !existingImageUrl.isEmpty()) {
            showRemotePhoto(existingImageUrl);
        }
    }

    private void showImageSourcePicker() {
        String[] options = {
                getString(R.string.source_camera),
                getString(R.string.source_gallery)
        };
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.choose_image_source)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        if (PermissionUtil.hasCameraPermission(this)) {
                            launchCamera();
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
                        }
                    } else {
                        galleryLauncher.launch("image/*");
                    }
                })
                .show();
    }

    private void launchCamera() {
        try {
            pendingCameraUri = ImageFileUtil.createTempCameraUri(this, "food_");
            cameraLauncher.launch(pendingCameraUri);
        } catch (IOException e) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_generic));
        }
    }

    private void onPhotoSelected(Uri uri) {
        selectedImageUri = uri;
        binding.tvPhotoError.setVisibility(View.GONE);
        binding.ivFoodPreview.setVisibility(View.VISIBLE);
        binding.ivPhotoPlaceholder.setVisibility(View.GONE);
        binding.tvPhotoLabel.setText(R.string.btn_change_food_photo);

        Glide.with(this)
                .load(uri)
                .centerCrop()
                .into(binding.ivFoodPreview);
    }

    private void showRemotePhoto(String imageUrl) {
        binding.tvPhotoError.setVisibility(View.GONE);
        binding.ivFoodPreview.setVisibility(View.VISIBLE);
        binding.ivPhotoPlaceholder.setVisibility(View.GONE);
        binding.tvPhotoLabel.setText(R.string.btn_change_food_photo);

        Glide.with(this)
                .load(imageUrl)
                .centerCrop()
                .into(binding.ivFoodPreview);
    }

    private void pickDateTime(int pickerMode) {
        long initialSelection;
        int titleRes;
        if (pickerMode == 0) {
            initialSelection = packedTimeMs > 0 ? packedTimeMs : MaterialDatePicker.todayInUtcMilliseconds();
            titleRes = R.string.label_packed_time;
        } else if (pickerMode == 2) {
            initialSelection = pickupDeadlineMs > 0 ? pickupDeadlineMs : MaterialDatePicker.todayInUtcMilliseconds();
            titleRes = R.string.label_pickup_deadline;
        } else {
            initialSelection = expiryTimeMs > 0 ? expiryTimeMs : MaterialDatePicker.todayInUtcMilliseconds();
            titleRes = R.string.label_expiry_time;
        }

        MaterialDatePicker<Long> datePicker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(titleRes)
                .setSelection(initialSelection)
                .build();

        datePicker.addOnPositiveButtonClickListener(utcSelection -> {
            Calendar utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            utcCal.setTimeInMillis(utcSelection);

            Calendar existing = Calendar.getInstance();
            if (pickerMode == 0 && packedTimeMs > 0) {
                existing.setTimeInMillis(packedTimeMs);
            } else if (pickerMode == 2 && pickupDeadlineMs > 0) {
                existing.setTimeInMillis(pickupDeadlineMs);
            } else if (pickerMode == 1 && expiryTimeMs > 0) {
                existing.setTimeInMillis(expiryTimeMs);
            }

            MaterialTimePicker timePicker = new MaterialTimePicker.Builder()
                    .setTimeFormat(TimeFormat.CLOCK_12H)
                    .setHour(existing.get(Calendar.HOUR_OF_DAY))
                    .setMinute(existing.get(Calendar.MINUTE))
                    .setTitleText(titleRes)
                    .build();

            timePicker.addOnPositiveButtonClickListener(v -> {
                Calendar localCal = Calendar.getInstance();
                localCal.set(
                        utcCal.get(Calendar.YEAR),
                        utcCal.get(Calendar.MONTH),
                        utcCal.get(Calendar.DAY_OF_MONTH),
                        timePicker.getHour(),
                        timePicker.getMinute(),
                        0
                );
                localCal.set(Calendar.MILLISECOND, 0);

                long selectedMillis = localCal.getTimeInMillis();
                if (pickerMode == 0) {
                    packedTimeMs = selectedMillis;
                    binding.btnPackedTime.setText(DateUtil.formatMillis(packedTimeMs));
                    binding.tvPackedTimeError.setVisibility(View.GONE);
                } else if (pickerMode == 2) {
                    pickupDeadlineMs = selectedMillis;
                    binding.btnPickupDeadline.setText(DateUtil.formatMillis(pickupDeadlineMs));
                } else {
                    expiryTimeMs = selectedMillis;
                    binding.btnExpiryTime.setText(DateUtil.formatMillis(expiryTimeMs));
                    binding.tvExpiryTimeError.setVisibility(View.GONE);
                }
            });
            timePicker.show(getSupportFragmentManager(), "TIME_PICKER");
        });

        datePicker.show(getSupportFragmentManager(), "DATE_PICKER");
    }

    private void openMapPicker() {
        Intent intent = new Intent(this, MapPickerActivity.class);
        if (latitude != 0.0 || longitude != 0.0) {
            intent.putExtra(Constants.EXTRA_LATITUDE, latitude);
            intent.putExtra(Constants.EXTRA_LONGITUDE, longitude);
            intent.putExtra(Constants.EXTRA_ADDRESS, getTrimmed(binding.etAddress.getText()));
        }
        mapPickerLauncher.launch(intent);
    }

    private void requestLocationAndFetch() {
        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }
        if (PermissionUtil.hasLocationPermission(this)) {
            fetchCurrentLocation();
        } else {
            locationPermissionLauncher.launch(PermissionUtil.LOCATION_PERMISSIONS);
        }
    }

    @SuppressLint("MissingPermission")
    private void fetchCurrentLocation() {
        showLoading(true, getString(R.string.loading_fetching_location));
        CancellationTokenSource cts = new CancellationTokenSource();
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.getToken())
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        latitude = location.getLatitude();
                        longitude = location.getLongitude();
                        updateCoordsDisplay();
                        reverseGeocode(latitude, longitude);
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
                        latitude = lastLoc.getLatitude();
                        longitude = lastLoc.getLongitude();
                        updateCoordsDisplay();
                        reverseGeocode(latitude, longitude);
                    } else {
                        showLoading(false, null);
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.msg_location_fetch_failed));
                    }
                })
                .addOnFailureListener(e -> {
                    showLoading(false, null);
                    DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.msg_location_fetch_failed));
                });
    }

    private void reverseGeocode(double lat, double lng) {
        MapUtil.reverseGeocodeWithCity(this, lat, lng, (addressLine, city) -> {
            showLoading(false, null);
            if (addressLine != null && !addressLine.isEmpty()) {
                binding.etAddress.setText(addressLine);
                binding.tilAddress.setError(null);
            }
            if (city != null && !city.isEmpty()) {
                resolvedCity = city;
            }
            DialogUtil.showSuccessSnackbar(binding.getRoot(), getString(R.string.msg_location_fetched));
        });
    }

    private void updateCoordsDisplay() {
        if (latitude != 0.0 || longitude != 0.0) {
            binding.tvLocationError.setVisibility(View.GONE);
            binding.tvCoordsStatus.setVisibility(View.VISIBLE);
            binding.tvCoordsStatus.setText(getString(R.string.label_location_coords_format, latitude, longitude));
        } else {
            binding.tvCoordsStatus.setVisibility(View.GONE);
        }
    }

    private void attemptSubmit() {
        if (isSubmitting) {
            return;
        }
        String title = getTrimmed(binding.etTitle.getText());
        String description = getTrimmed(binding.etDescription.getText());
        String quantityStr = getTrimmed(binding.etQuantity.getText());
        String address = getTrimmed(binding.etAddress.getText());

        boolean hasError = false;
        binding.tvPhotoError.setVisibility(View.GONE);

        String titleErr = Validator.validateDonationTitle(this, title);
        binding.tilTitle.setError(titleErr);
        if (titleErr != null) hasError = true;

        String descErr = Validator.validateDonationDescription(this, description);
        binding.tilDescription.setError(descErr);
        if (descErr != null) hasError = true;

        String qtyErr = Validator.validateDonationQuantity(this, quantityStr);
        binding.tilQuantity.setError(qtyErr);
        if (qtyErr != null) hasError = true;

        if (packedTimeMs <= 0L) {
            binding.tvPackedTimeError.setText(R.string.error_packed_time_required);
            binding.tvPackedTimeError.setVisibility(View.VISIBLE);
            hasError = true;
        } else {
            binding.tvPackedTimeError.setVisibility(View.GONE);
        }

        String expiryErr = Validator.validateExpiryTime(this, packedTimeMs, expiryTimeMs);
        if (expiryErr != null) {
            binding.tvExpiryTimeError.setText(expiryErr);
            binding.tvExpiryTimeError.setVisibility(View.VISIBLE);
            hasError = true;
        } else {
            binding.tvExpiryTimeError.setVisibility(View.GONE);
        }

        String addrErr = Validator.validateAddress(this, address);
        binding.tilAddress.setError(addrErr);
        if (addrErr != null) hasError = true;

        if (latitude == 0.0 && longitude == 0.0) {
            binding.tvLocationError.setVisibility(View.VISIBLE);
            hasError = true;
        } else {
            binding.tvLocationError.setVisibility(View.GONE);
        }

        if (hasError) {
            return;
        }

        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }

        String foodType = binding.chipNonVeg.isChecked()
                ? Constants.FOOD_TYPE_NON_VEG
                : Constants.FOOD_TYPE_VEG;
        String category = getTrimmed(binding.actvFoodCategory.getText());
        if (category.isEmpty()) {
            category = Constants.FOOD_CATEGORIES[0];
        }
        String unit = getTrimmed(binding.actvUnit.getText());
        if (unit.isEmpty()) {
            unit = Constants.QUANTITY_UNITS[4];
        }
        int totalQty = Integer.parseInt(quantityStr);

        Donation donation = existingDonation != null ? existingDonation : new Donation();
        donation.setTitle(title);
        donation.setDescription(description);
        donation.setFoodType(foodType);
        donation.setFoodCategory(category);
        donation.setQuantity(totalQty);
        donation.setTotalQuantity(totalQty);
        donation.setAvailableQuantity(totalQty);
        donation.setUnit(unit);
        donation.setCity(resolvedCity);
        donation.setPackedTime(new Timestamp(new Date(packedTimeMs)));
        donation.setExpiryTime(new Timestamp(new Date(expiryTimeMs)));
        if (pickupDeadlineMs > 0L) {
            donation.setPickupDeadline(new Timestamp(new Date(pickupDeadlineMs)));
        }
        donation.setUrgent(binding.switchMarkUrgent.isChecked());
        donation.setAddress(address);
        donation.setLatitude(latitude);
        donation.setLongitude(longitude);

        boolean isEditMode = editDonationId != null && !editDonationId.isEmpty();
        isSubmitting = true;
        binding.btnSubmitDonation.setEnabled(false);
        if (isEditMode) {
            donation.setId(editDonationId);
            donation.setImageUrl(existingImageUrl != null ? existingImageUrl : "");
            donorViewModel.updateDonation(donation, selectedImageUri).observe(this, res -> {
                if (res.status == Resource.Status.LOADING) {
                    showLoading(true, getString(R.string.loading_updating_donation));
                } else if (res.status == Resource.Status.SUCCESS) {
                    isSubmitting = false;
                    binding.btnSubmitDonation.setEnabled(true);
                    showLoading(false, null);
                    Toast.makeText(this, R.string.msg_donation_updated, Toast.LENGTH_LONG).show();
                    finish();
                } else if (res.status == Resource.Status.ERROR) {
                    isSubmitting = false;
                    binding.btnSubmitDonation.setEnabled(true);
                    showLoading(false, null);
                    DialogUtil.showErrorSnackbar(binding.getRoot(),
                            res.message != null ? res.message : getString(R.string.error_generic));
                }
            });
        } else {
            donorViewModel.createDonation(donation, selectedImageUri).observe(this, res -> {
                if (res.status == Resource.Status.LOADING) {
                    showLoading(true, getString(R.string.loading_posting_donation));
                } else if (res.status == Resource.Status.SUCCESS) {
                    isSubmitting = false;
                    binding.btnSubmitDonation.setEnabled(true);
                    showLoading(false, null);
                    Toast.makeText(this, R.string.msg_donation_posted, Toast.LENGTH_LONG).show();
                    finish();
                } else if (res.status == Resource.Status.ERROR) {
                    isSubmitting = false;
                    binding.btnSubmitDonation.setEnabled(true);
                    showLoading(false, null);
                    DialogUtil.showErrorSnackbar(binding.getRoot(),
                            res.message != null ? res.message : getString(R.string.error_generic));
                }
            });
        }
    }

    private void showLoading(boolean show, String message) {
        if (loadingDialog == null) {
            return;
        }
        if (show && !loadingDialog.isShowing() && !isFinishing()) {
            if (message != null) {
                android.widget.TextView tv = loadingDialog.findViewById(R.id.tvLoadingMessage);
                if (tv != null) {
                    tv.setText(message);
                }
            }
            loadingDialog.show();
        } else if (!show && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
    }

    private String getTrimmed(Editable editable) {
        return editable == null ? "" : editable.toString().trim();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putParcelable(STATE_IMAGE_URI, selectedImageUri);
        outState.putParcelable(STATE_CAMERA_URI, pendingCameraUri);
        outState.putString(STATE_EXISTING_URL, existingImageUrl);
        outState.putLong(STATE_PACKED_MS, packedTimeMs);
        outState.putLong(STATE_EXPIRY_MS, expiryTimeMs);
        outState.putLong(STATE_DEADLINE_MS, pickupDeadlineMs);
        outState.putDouble(STATE_LAT, latitude);
        outState.putDouble(STATE_LNG, longitude);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (loadingDialog != null && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
    }
}
