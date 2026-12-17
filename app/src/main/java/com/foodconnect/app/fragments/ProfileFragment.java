package com.foodconnect.app.fragments;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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
import com.foodconnect.app.databinding.DialogReportIssueBinding;
import com.foodconnect.app.databinding.FragmentProfileBinding;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.ImageFileUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.PermissionUtil;
import com.foodconnect.app.utils.PreferenceManager;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.utils.RoleRouter;
import com.foodconnect.app.utils.Validator;
import com.foodconnect.app.viewmodels.AuthViewModel;
import com.foodconnect.app.viewmodels.ProfileViewModel;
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
        loadingDialog = DialogUtil.createLoadingDialog(requireActivity(), getString(R.string.loading_please_wait));

        if (savedInstanceState != null) {
            selectedPhotoUri = ImageFileUtil.getParcelableUri(savedInstanceState, STATE_PHOTO_URI);
            pendingCameraUri = ImageFileUtil.getParcelableUri(savedInstanceState, STATE_CAMERA_URI);
        }

        setupListeners();
        loadUserProfile();
    }

    private void setupListeners() {
        DialogUtil.clearErrorOnType(binding.tilName, binding.etName);
        DialogUtil.clearErrorOnType(binding.tilPhone, binding.etPhone);
        DialogUtil.clearErrorOnType(binding.tilAddress, binding.etAddress);

        DialogUtil.setSafeOnClickListener(binding.fabChangePhoto, v -> showImageSourcePicker());
        DialogUtil.setSafeOnClickListener(binding.btnSaveProfile, v -> saveProfile());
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
        binding.tvDisplayName.setText(user.getName());
        binding.tvDisplayEmail.setText(user.getEmail());
        binding.chipRoleBadge.setText(user.getRole());

        binding.etName.setText(user.getName());
        binding.etPhone.setText(user.getPhone());
        binding.etAddress.setText(user.getAddress() != null ? user.getAddress() : "");

        if (Constants.ROLE_NGO.equals(user.getRole()) && user.getRegNo() != null && !user.getRegNo().isEmpty()) {
            binding.tvNgoRegNo.setVisibility(View.VISIBLE);
            binding.tvNgoRegNo.setText(getString(R.string.label_ngo_reg_format, user.getRegNo()));
        } else {
            binding.tvNgoRegNo.setVisibility(View.GONE);
        }

        if (selectedPhotoUri != null) {
            Glide.with(this)
                    .load(selectedPhotoUri)
                    .placeholder(R.drawable.ic_default_avatar)
                    .circleCrop()
                    .into(binding.ivProfilePhoto);
        } else if (user.getPhotoUrl() != null && !user.getPhotoUrl().isEmpty()) {
            Glide.with(this)
                    .load(user.getPhotoUrl())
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

        if (!NetworkUtil.isNetworkAvailable(requireContext())) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }

        profileViewModel.updateProfile(name, phone, address, selectedPhotoUri)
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
