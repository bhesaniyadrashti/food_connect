package com.foodconnect.app.fragments;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.foodconnect.app.R;
import com.foodconnect.app.activities.ChangePasswordActivity;
import com.foodconnect.app.activities.MapPickerActivity;
import com.foodconnect.app.activities.UserProfileActivity;
import com.foodconnect.app.databinding.DialogReportIssueBinding;
import com.foodconnect.app.databinding.DialogRequestVerificationBinding;
import com.foodconnect.app.databinding.FragmentProfileBinding;
import com.foodconnect.app.models.User;
import com.foodconnect.app.repositories.VerificationRepository;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.ImageFileUtil;
import com.foodconnect.app.utils.MapUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.PermissionUtil;
import com.foodconnect.app.utils.PreferenceManager;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.utils.RoleRouter;
import com.foodconnect.app.utils.Validator;
import com.foodconnect.app.viewmodels.AuthViewModel;
import com.foodconnect.app.viewmodels.ProfileViewModel;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.IOException;

/**
 * Reusable Profile Fragment shared across Donor, NGO, and Admin dashboards.
 * Supports viewing/editing profile details, uploading profile photo, changing password,
 * submitting issue reports, and logging out.
 */
public class ProfileFragment extends Fragment {

    private static final String STATE_PHOTO_URI = "state_profile_photo_uri";
    private static final String STATE_CAMERA_URI = "state_profile_camera_uri";

    private FragmentProfileBinding binding;
    private ProfileViewModel profileViewModel;
    private AuthViewModel authViewModel;
    private PreferenceManager preferenceManager;
    private AlertDialog loadingDialog;

    private Uri selectedPhotoUri = null;
    private Uri pendingCameraUri = null;
    private Uri verificationDocUri = null;
    private TextView activeDocStatusView = null;
    private User currentUser = null;
    private double selectedLat = 0.0;
    private double selectedLng = 0.0;
    private String selectedCity = "";
    private FusedLocationProviderClient fusedLocationClient;
    private final VerificationRepository verificationRepository = new VerificationRepository();

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (PermissionUtil.hasLocationPermission(requireContext())) {
                    fetchCurrentLocation();
                } else if (!PermissionUtil.shouldShowLocationRationale(requireActivity())) {
                    PermissionUtil.showSettingsRedirectDialog(
                            requireActivity(),
                            getString(R.string.permission_location_title),
                            getString(R.string.msg_location_permission_denied_manual)
                    );
                } else {
                    DialogUtil.showErrorSnackbar(binding.getRoot(),
                            getString(R.string.msg_location_permission_denied_manual));
                }
            });

    private final ActivityResultLauncher<Intent> mapPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    double lat = result.getData().getDoubleExtra(Constants.EXTRA_LATITUDE, 0.0);
                    double lng = result.getData().getDoubleExtra(Constants.EXTRA_LONGITUDE, 0.0);
                    String addr = result.getData().getStringExtra(Constants.EXTRA_ADDRESS);
                    if (lat != 0.0 || lng != 0.0) {
                        selectedLat = lat;
                        selectedLng = lng;
                        updateCoordsDisplay();
                        if (addr != null && !addr.trim().isEmpty()) {
                            binding.etAddress.setText(addr.trim());
                            if (currentUser != null && currentUser.isBusinessDonor()
                                    && (binding.etBusinessAddress.getText() == null
                                    || binding.etBusinessAddress.getText().toString().trim().isEmpty())) {
                                binding.etBusinessAddress.setText(addr.trim());
                            }
                        }
                        MapUtil.reverseGeocodeWithCity(requireContext(), lat, lng, (line, city) -> {
                            if (city != null && !city.isEmpty()) {
                                selectedCity = city;
                            }
                        });
                        DialogUtil.showSuccessSnackbar(binding.getRoot(), getString(R.string.msg_profile_location_updated));
                    }
                }
            });

    private final ActivityResultLauncher<String> verificationDocLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    verificationDocUri = uri;
                    if (activeDocStatusView != null) {
                        activeDocStatusView.setText(R.string.msg_verification_doc_attached);
                        activeDocStatusView.setVisibility(View.VISIBLE);
                    }
                }
            });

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
                } else if (!PermissionUtil.shouldShowCameraRationale(requireActivity())) {
                    PermissionUtil.showSettingsRedirectDialog(
                            requireActivity(),
                            getString(R.string.permission_camera_title),
                            getString(R.string.permission_camera_rationale)
                    );
                } else {
                    DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_permission_denied));
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        profileViewModel = new ViewModelProvider(this).get(ProfileViewModel.class);
        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        preferenceManager = new PreferenceManager(requireContext());
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());
        loadingDialog = DialogUtil.createLoadingDialog(requireActivity(), getString(R.string.loading_please_wait));

        if (savedInstanceState != null) {
            selectedPhotoUri = ImageFileUtil.getParcelableUri(savedInstanceState, STATE_PHOTO_URI);
            pendingCameraUri = ImageFileUtil.getParcelableUri(savedInstanceState, STATE_CAMERA_URI);
        }

        setupListeners();
        loadUserProfile();
    }

    private void setupListeners() {
        ArrayAdapter<String> bizTypeAdapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_list_item_1, Constants.BUSINESS_TYPES);
        binding.actvBusinessType.setAdapter(bizTypeAdapter);

        DialogUtil.clearErrorOnType(binding.tilName, binding.etName);
        DialogUtil.clearErrorOnType(binding.tilPhone, binding.etPhone);
        DialogUtil.clearErrorOnType(binding.tilAddress, binding.etAddress);
        DialogUtil.clearErrorOnType(binding.tilBusinessName, binding.etBusinessName);
        DialogUtil.clearErrorOnType(binding.tilBusinessAddress, binding.etBusinessAddress);

        DialogUtil.setSafeOnClickListener(binding.fabChangePhoto, v -> showImageSourcePicker());
        DialogUtil.setSafeOnClickListener(binding.btnSetLocationGps, v -> requestLocationAndFetch());
        DialogUtil.setSafeOnClickListener(binding.btnSetLocationMap, v -> openMapPicker());
        DialogUtil.setSafeOnClickListener(binding.btnSaveProfile, v -> saveProfile());
        DialogUtil.setSafeOnClickListener(binding.btnViewReviews, v -> {
            if (currentUser != null && currentUser.getUid() != null) {
                Intent intent = new Intent(requireContext(), UserProfileActivity.class);
                intent.putExtra(Constants.EXTRA_USER_ID, currentUser.getUid());
                startActivity(intent);
            }
        });
        DialogUtil.setSafeOnClickListener(binding.btnRequestVerification, v -> showVerificationDialog());
        DialogUtil.setSafeOnClickListener(binding.btnChangePassword, v ->
                startActivity(new Intent(requireContext(), ChangePasswordActivity.class)));
        DialogUtil.setSafeOnClickListener(binding.btnReportIssue, v -> showReportDialog());
        DialogUtil.setSafeOnClickListener(binding.btnLogout, v ->
                RoleRouter.confirmAndLogout(requireActivity(), authViewModel, preferenceManager));
    }

    private void loadUserProfile() {
        if (!NetworkUtil.isNetworkAvailable(requireContext())) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }

        profileViewModel.loadProfile().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.LOADING) {
                showLoading(true, getString(R.string.loading_please_wait));
            } else if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                showLoading(false, null);
                bindUser(resource.data);
            } else if (resource.status == Resource.Status.ERROR) {
                showLoading(false, null);
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        resource.message != null ? resource.message : getString(R.string.error_generic));
            }
        });
    }

    private void bindUser(User user) {
        this.currentUser = user;
        binding.tvDisplayName.setText(user.getDisplayIdentity());
        binding.tvDisplayEmail.setText(user.getEmail());

        String roleText = user.getRole();
        if (user.isBusinessDonor()) {
            roleText = user.getBusinessType() != null && !user.getBusinessType().isEmpty()
                    ? user.getBusinessType() + " Donor"
                    : "Business Donor";
            binding.tvBusinessOwnerSub.setText(user.getName());
            binding.tvBusinessOwnerSub.setVisibility(View.VISIBLE);
        } else {
            binding.tvBusinessOwnerSub.setVisibility(View.GONE);
        }
        binding.chipRoleBadge.setText(roleText);

        if (user.getVerificationBadge() != null && !user.getVerificationBadge().isEmpty()) {
            binding.chipVerifiedBadge.setText(user.getVerificationBadge());
            binding.chipVerifiedBadge.setVisibility(View.VISIBLE);
        } else {
            binding.chipVerifiedBadge.setVisibility(View.GONE);
        }

        binding.tvProfileStats.setText(getString(
                R.string.label_rating_summary_format,
                user.getAverageRating(),
                user.getTotalReviews()));

        binding.etName.setText(user.getName());
        binding.etPhone.setText(user.getPhone());
        binding.etAddress.setText(user.getAddress() != null ? user.getAddress() : "");
        if (user.getLatitude() != 0.0 || user.getLongitude() != 0.0) {
            selectedLat = user.getLatitude();
            selectedLng = user.getLongitude();
        }
        selectedCity = user.getCity() != null ? user.getCity() : "";
        updateCoordsDisplay();

        if (user.isBusinessDonor()) {
            binding.layoutBusinessProfile.setVisibility(View.VISIBLE);
            binding.etBusinessName.setText(user.getBusinessName() != null ? user.getBusinessName() : "");
            String bizType = user.getBusinessType() != null && !user.getBusinessType().isEmpty()
                    ? user.getBusinessType() : Constants.BUSINESS_TYPES[0];
            binding.actvBusinessType.setText(bizType, false);
            binding.etBusinessAddress.setText(user.getBusinessAddress() != null ? user.getBusinessAddress() : "");
            binding.etBusinessDesc.setText(user.getBusinessDescription() != null ? user.getBusinessDescription() : "");
        } else {
            binding.layoutBusinessProfile.setVisibility(View.GONE);
        }

        if (Constants.ROLE_NGO.equals(user.getRole()) && user.getRegNo() != null && !user.getRegNo().isEmpty()) {
            binding.tvNgoRegNo.setVisibility(View.VISIBLE);
            binding.tvNgoRegNo.setText(getString(R.string.label_ngo_reg_format, user.getRegNo()));
        } else {
            binding.tvNgoRegNo.setVisibility(View.GONE);
        }

        boolean eligibleForBadge = Constants.ROLE_DONOR.equals(user.getRole())
                || Constants.ROLE_NGO.equals(user.getRole());
        boolean alreadyVerified = user.getVerificationBadge() != null && !user.getVerificationBadge().isEmpty();
        boolean isPending = Constants.VERIFICATION_PENDING.equals(user.getVerificationStatus());
        binding.tvVerificationPending.setVisibility(eligibleForBadge && isPending && !alreadyVerified ? View.VISIBLE : View.GONE);
        binding.btnRequestVerification.setVisibility(eligibleForBadge && !isPending && !alreadyVerified ? View.VISIBLE : View.GONE);

        String effectivePhoto = user.getEffectiveAvatarUrl();
        if (selectedPhotoUri != null) {
            Glide.with(this)
                    .load(selectedPhotoUri)
                    .placeholder(R.drawable.ic_default_avatar)
                    .circleCrop()
                    .into(binding.ivProfilePhoto);
        } else if (effectivePhoto != null && !effectivePhoto.isEmpty()) {
            Glide.with(this)
                    .load(effectivePhoto)
                    .placeholder(R.drawable.ic_default_avatar)
                    .error(R.drawable.ic_default_avatar)
                    .circleCrop()
                    .into(binding.ivProfilePhoto);
        } else {
            binding.ivProfilePhoto.setImageResource(R.drawable.ic_default_avatar);
        }
    }

    private void showImageSourcePicker() {
        String[] options = {
                getString(R.string.source_camera),
                getString(R.string.source_gallery)
        };
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.choose_image_source)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        if (PermissionUtil.hasCameraPermission(requireContext())) {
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
            pendingCameraUri = ImageFileUtil.createTempCameraUri(requireContext(), "profile_");
            cameraLauncher.launch(pendingCameraUri);
        } catch (IOException e) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_generic));
        }
    }

    private void onPhotoSelected(Uri uri) {
        selectedPhotoUri = uri;
        Glide.with(this)
                .load(uri)
                .placeholder(R.drawable.ic_default_avatar)
                .circleCrop()
                .into(binding.ivProfilePhoto);
    }

    private void saveProfile() {
        String name = getTrimmed(binding.etName.getText());
        String phone = getTrimmed(binding.etPhone.getText());
        String address = getTrimmed(binding.etAddress.getText());

        String nameErr = Validator.validateName(requireContext(), name);
        String phoneErr = Validator.validatePhone(requireContext(), phone);
        String addressErr = Validator.validateAddress(requireContext(), address);

        binding.tilName.setError(nameErr);
        binding.tilPhone.setError(phoneErr);
        binding.tilAddress.setError(addressErr);

        if (nameErr != null || phoneErr != null || addressErr != null) {
            return;
        }

        boolean isBusiness = currentUser != null && currentUser.isBusinessDonor();
        String bizName = "";
        String bizType = "";
        String bizAddr = "";
        String bizDesc = "";
        if (isBusiness) {
            bizName = getTrimmed(binding.etBusinessName.getText());
            bizType = getTrimmed(binding.actvBusinessType.getText());
            bizAddr = getTrimmed(binding.etBusinessAddress.getText());
            bizDesc = getTrimmed(binding.etBusinessDesc.getText());

            String bizNameErr = Validator.validateNonEmptyText(
                    requireContext(), bizName, R.string.error_business_name_required);
            binding.tilBusinessName.setError(bizNameErr);
            String bizAddrErr = Validator.validateAddress(requireContext(), bizAddr);
            binding.tilBusinessAddress.setError(bizAddrErr);
            if (bizNameErr != null || bizAddrErr != null) {
                return;
            }
        }

        if (!NetworkUtil.isNetworkAvailable(requireContext())) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }

        profileViewModel.updateFullProfileWithLocation(
                        name, phone, address, selectedPhotoUri,
                        isBusiness, bizName, bizType, bizAddr, bizDesc,
                        selectedLat, selectedLng, selectedCity)
                .observe(getViewLifecycleOwner(), resource -> {
                    if (resource.status == Resource.Status.LOADING) {
                        showLoading(true, getString(R.string.loading_updating_profile));
                    } else if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                        showLoading(false, null);
                        selectedPhotoUri = null;
                        bindUser(resource.data);
                        DialogUtil.showSuccessSnackbar(binding.getRoot(), getString(R.string.msg_profile_updated));
                    } else if (resource.status == Resource.Status.ERROR) {
                        showLoading(false, null);
                        DialogUtil.showErrorSnackbar(binding.getRoot(),
                                resource.message != null ? resource.message : getString(R.string.error_generic));
                    }
                });
    }

    private void openMapPicker() {
        Intent intent = new Intent(requireContext(), MapPickerActivity.class);
        if (selectedLat != 0.0 || selectedLng != 0.0) {
            intent.putExtra(Constants.EXTRA_LATITUDE, selectedLat);
            intent.putExtra(Constants.EXTRA_LONGITUDE, selectedLng);
            intent.putExtra(Constants.EXTRA_ADDRESS, getTrimmed(binding.etAddress.getText()));
        }
        mapPickerLauncher.launch(intent);
    }

    private void requestLocationAndFetch() {
        if (!NetworkUtil.isNetworkAvailable(requireContext())) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }
        if (PermissionUtil.hasLocationPermission(requireContext())) {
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
                    if (location != null && isAdded()) {
                        applyResolvedProfileLocation(location.getLatitude(), location.getLongitude());
                    } else if (isAdded()) {
                        fallbackToLastProfileLocation();
                    }
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) fallbackToLastProfileLocation();
                });
    }

    @SuppressLint("MissingPermission")
    private void fallbackToLastProfileLocation() {
        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(lastLoc -> {
                    if (lastLoc != null && isAdded()) {
                        applyResolvedProfileLocation(lastLoc.getLatitude(), lastLoc.getLongitude());
                    } else if (isAdded()) {
                        showLoading(false, null);
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.msg_location_fetch_failed));
                    }
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) {
                        showLoading(false, null);
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.msg_location_fetch_failed));
                    }
                });
    }

    private void applyResolvedProfileLocation(double lat, double lng) {
        selectedLat = lat;
        selectedLng = lng;
        updateCoordsDisplay();
        MapUtil.reverseGeocodeWithCity(requireContext(), lat, lng, (addressLine, city) -> {
            if (!isAdded()) return;
            showLoading(false, null);
            if (addressLine != null && !addressLine.isEmpty()) {
                binding.etAddress.setText(addressLine);
                binding.tilAddress.setError(null);
            }
            if (city != null && !city.isEmpty()) {
                selectedCity = city;
            }
            DialogUtil.showSuccessSnackbar(binding.getRoot(), getString(R.string.msg_location_fetched));
        });
    }

    private void updateCoordsDisplay() {
        if (binding == null) return;
        if (selectedLat != 0.0 || selectedLng != 0.0) {
            binding.tvProfileCoords.setVisibility(View.VISIBLE);
            binding.tvProfileCoords.setText(getString(R.string.label_location_coords_format, selectedLat, selectedLng));
        } else {
            binding.tvProfileCoords.setVisibility(View.GONE);
        }
    }

    private void showVerificationDialog() {
        if (currentUser == null) return;
        verificationDocUri = null;
        DialogRequestVerificationBinding dialogBinding =
                DialogRequestVerificationBinding.inflate(getLayoutInflater());
        String suggestedBadge = VerificationRepository.resolveSuggestedBadge(currentUser);
        dialogBinding.tvRequestedBadgeInfo.setText(
                getString(R.string.label_requested_badge_format, suggestedBadge));
        activeDocStatusView = dialogBinding.tvDocStatus;
        dialogBinding.btnAttachDoc.setOnClickListener(v -> verificationDocLauncher.launch("image/*"));

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.title_request_verification)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, (d, w) -> activeDocStatusView = null)
                .setPositiveButton(R.string.btn_submit_verification, null)
                .create();

        dialog.setOnShowListener(d ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                    if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                        return;
                    }
                    String notes = getTrimmed(dialogBinding.etVerificationNotes.getText());
                    dialog.dismiss();
                    activeDocStatusView = null;
                    verificationRepository.submitVerificationRequest(
                            currentUser, suggestedBadge, notes, verificationDocUri)
                            .observe(getViewLifecycleOwner(), res -> {
                                if (res.status == Resource.Status.LOADING) {
                                    showLoading(true, getString(R.string.loading_please_wait));
                                } else if (res.status == Resource.Status.SUCCESS) {
                                    showLoading(false, null);
                                    DialogUtil.showSuccessSnackbar(binding.getRoot(),
                                            getString(R.string.msg_verification_submitted));
                                    loadUserProfile();
                                } else if (res.status == Resource.Status.ERROR) {
                                    showLoading(false, null);
                                    DialogUtil.showErrorSnackbar(binding.getRoot(),
                                            res.message != null ? res.message : getString(R.string.error_generic));
                                }
                            });
                }));
        dialog.show();
    }

    private void showReportDialog() {
        DialogReportIssueBinding dialogBinding = DialogReportIssueBinding.inflate(getLayoutInflater());
        DialogUtil.clearErrorOnType(dialogBinding.tilReportMessage, dialogBinding.etReportMessage);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_report_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.btn_submit, null)
                .create();

        dialog.setOnShowListener(d ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                    String message = getTrimmed(dialogBinding.etReportMessage.getText());
                    String err = Validator.validateNonEmptyText(
                            requireContext(), message, R.string.error_report_empty);
                    dialogBinding.tilReportMessage.setError(err);
                    if (err != null) {
                        return;
                    }
                    if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                        return;
                    }
                    dialog.dismiss();
                    submitReport(message);
                })
        );
        dialog.show();
    }

    private void submitReport(String message) {
        profileViewModel.submitReport(message).observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.LOADING) {
                showLoading(true, getString(R.string.loading_submitting_report));
            } else if (resource.status == Resource.Status.SUCCESS) {
                showLoading(false, null);
                Toast.makeText(requireContext(), R.string.msg_report_submitted, Toast.LENGTH_LONG).show();
            } else if (resource.status == Resource.Status.ERROR) {
                showLoading(false, null);
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        resource.message != null ? resource.message : getString(R.string.error_generic));
            }
        });
    }

    private void showLoading(boolean show, String message) {
        if (loadingDialog == null) {
            return;
        }
        if (show && !loadingDialog.isShowing() && isAdded()) {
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
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putParcelable(STATE_PHOTO_URI, selectedPhotoUri);
        outState.putParcelable(STATE_CAMERA_URI, pendingCameraUri);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (loadingDialog != null && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
        binding = null;
    }
}
