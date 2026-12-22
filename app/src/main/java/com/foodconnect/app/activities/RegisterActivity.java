package com.foodconnect.app.activities;

import android.Manifest;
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
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ActivityRegisterBinding;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.ImageFileUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.PermissionUtil;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.utils.Validator;
import com.foodconnect.app.viewmodels.AuthViewModel;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.IOException;

/**
 * Registration screen for Donors and NGOs with strict validations and NGO certificate upload.
 */
public class RegisterActivity extends AppCompatActivity {

    private static final String STATE_ROLE = "state_selected_role";
    private static final String STATE_CERT_URI = "state_selected_cert_uri";
    private static final String STATE_CAMERA_URI = "state_camera_uri";

    private ActivityRegisterBinding binding;
    private AuthViewModel authViewModel;
    private AlertDialog loadingDialog;

    private String selectedRole = null;
    private Uri selectedCertificateUri = null;
    private Uri pendingCameraUri = null;
    private boolean isSubmitting = false;

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    onCertificateSelected(uri);
                }
            });

    private final ActivityResultLauncher<Uri> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && pendingCameraUri != null) {
                    onCertificateSelected(pendingCameraUri);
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        loadingDialog = DialogUtil.createLoadingDialog(this, getString(R.string.loading_creating_account));

        ArrayAdapter<String> bizAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_list_item_1, Constants.BUSINESS_TYPES);
        binding.actvBusinessType.setAdapter(bizAdapter);
        binding.actvBusinessType.setText(Constants.BUSINESS_TYPES[0], false);

        if (savedInstanceState != null) {
            selectedRole = savedInstanceState.getString(STATE_ROLE);
            selectedCertificateUri = ImageFileUtil.getParcelableUri(savedInstanceState, STATE_CERT_URI);
            pendingCameraUri = ImageFileUtil.getParcelableUri(savedInstanceState, STATE_CAMERA_URI);
            if (selectedRole != null) {
                updateRoleSelectionUi();
            }
            if (selectedCertificateUri != null) {
                onCertificateSelected(selectedCertificateUri);
            }
        }

        setupListeners();
    }

    private void setupListeners() {
        binding.btnBack.setOnClickListener(v -> finish());
        binding.tvSignIn.setOnClickListener(v -> finish());

        binding.cardRoleDonor.setOnClickListener(v -> selectRole(Constants.ROLE_DONOR));
        binding.cardRoleNgo.setOnClickListener(v -> selectRole(Constants.ROLE_NGO));
        binding.cardRoleReceiver.setOnClickListener(v -> selectRole(Constants.ROLE_RECEIVER));
        binding.chipGroupDonorType.setOnCheckedStateChangeListener((group, checkedIds) -> {
            boolean isBusiness = checkedIds.contains(R.id.chipDonorBusiness);
            binding.layoutBusinessFields.setVisibility(isBusiness ? View.VISIBLE : View.GONE);
            if (!isBusiness) {
                binding.tilBusinessName.setError(null);
                binding.tilBusinessAddress.setError(null);
            }
        });

        DialogUtil.setSafeOnClickListener(binding.layoutUploadCertificate, v -> showImageSourcePicker());
        DialogUtil.setSafeOnClickListener(binding.btnRegister, v -> attemptRegistration());

        DialogUtil.clearErrorOnType(binding.tilName, binding.etName);
        DialogUtil.clearErrorOnType(binding.tilEmail, binding.etEmail);
        DialogUtil.clearErrorOnType(binding.tilPhone, binding.etPhone);
        DialogUtil.clearErrorOnType(binding.tilRegNo, binding.etRegNo);
        DialogUtil.clearErrorOnType(binding.tilBusinessName, binding.etBusinessName);
        DialogUtil.clearErrorOnType(binding.tilBusinessAddress, binding.etBusinessAddress);
        DialogUtil.clearErrorOnType(binding.tilPassword, binding.etPassword);
        DialogUtil.clearErrorOnType(binding.tilConfirmPassword, binding.etConfirmPassword);
    }

    private void selectRole(String role) {
        selectedRole = role;
        binding.tvRoleError.setVisibility(View.GONE);
        updateRoleSelectionUi();
    }

    private void updateRoleSelectionUi() {
        boolean isDonor = Constants.ROLE_DONOR.equals(selectedRole);
        boolean isNgo = Constants.ROLE_NGO.equals(selectedRole);
        boolean isReceiver = Constants.ROLE_RECEIVER.equals(selectedRole);

        styleRoleCard(binding.cardRoleDonor, isDonor);
        styleRoleCard(binding.cardRoleNgo, isNgo);
        styleRoleCard(binding.cardRoleReceiver, isReceiver);

        binding.layoutDonorType.setVisibility(isDonor ? View.VISIBLE : View.GONE);
        if (!isDonor) {
            binding.tilBusinessName.setError(null);
            binding.tilBusinessAddress.setError(null);
        }

        binding.layoutNgoVerification.setVisibility(isNgo ? View.VISIBLE : View.GONE);
        if (!isNgo) {
            binding.tilRegNo.setError(null);
            binding.tvCertificateError.setVisibility(View.GONE);
        }
    }

    private void styleRoleCard(MaterialCardView card, boolean selected) {
        int strokeColor = ContextCompat.getColor(
                this, selected ? R.color.md_theme_primary : R.color.color_divider);
        int bgColor = ContextCompat.getColor(
                this, selected ? R.color.md_theme_secondaryContainer : R.color.md_theme_surface);
        card.setStrokeColor(strokeColor);
        card.setStrokeWidth(selected ? 4 : 2);
        card.setCardBackgroundColor(bgColor);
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
                        checkCameraPermissionAndLaunch();
                    } else {
                        galleryLauncher.launch("image/*");
                    }
                })
                .show();
    }

    private void checkCameraPermissionAndLaunch() {
        if (PermissionUtil.hasCameraPermission(this)) {
            launchCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCamera() {
        try {
            pendingCameraUri = ImageFileUtil.createTempCameraUri(this, "ngo_cert_");
            cameraLauncher.launch(pendingCameraUri);
        } catch (IOException e) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_generic));
        }
    }

    private void onCertificateSelected(Uri uri) {
        selectedCertificateUri = uri;
        binding.tvCertificateError.setVisibility(View.GONE);
        binding.ivCertificatePreview.setVisibility(View.VISIBLE);
        binding.ivUploadIcon.setVisibility(View.GONE);
        binding.tvUploadCertLabel.setText(R.string.btn_change_certificate);

        Glide.with(this)
                .load(uri)
                .centerCrop()
                .into(binding.ivCertificatePreview);
    }

    private void attemptRegistration() {
        if (isSubmitting) {
            return;
        }
        String name = getTrimmedText(binding.etName.getText());
        String email = getTrimmedText(binding.etEmail.getText());
        String phone = getTrimmedText(binding.etPhone.getText());
        String password = binding.etPassword.getText() == null ? "" : binding.etPassword.getText().toString();
        String confirmPassword = binding.etConfirmPassword.getText() == null
                ? "" : binding.etConfirmPassword.getText().toString();
        String regNo = getTrimmedText(binding.etRegNo.getText());

        boolean hasError = false;

        if (selectedRole == null) {
            binding.tvRoleError.setVisibility(View.VISIBLE);
            hasError = true;
        } else {
            binding.tvRoleError.setVisibility(View.GONE);
        }

        String nameErr = Validator.validateName(this, name);
        binding.tilName.setError(nameErr);
        if (nameErr != null) hasError = true;

        String emailErr = Validator.validateEmail(this, email);
        binding.tilEmail.setError(emailErr);
        if (emailErr != null) hasError = true;

        String phoneErr = Validator.validatePhone(this, phone);
        binding.tilPhone.setError(phoneErr);
        if (phoneErr != null) hasError = true;

        if (Constants.ROLE_DONOR.equals(selectedRole) && binding.chipDonorBusiness.isChecked()) {
            String bizName = getTrimmedText(binding.etBusinessName.getText());
            String bizNameErr = Validator.validateNonEmptyText(
                    this, bizName, R.string.error_business_name_required);
            binding.tilBusinessName.setError(bizNameErr);
            if (bizNameErr != null) hasError = true;

            String bizAddr = getTrimmedText(binding.etBusinessAddress.getText());
            String bizAddrErr = Validator.validateAddress(this, bizAddr);
            binding.tilBusinessAddress.setError(bizAddrErr);
            if (bizAddrErr != null) hasError = true;
        }

        if (Constants.ROLE_NGO.equals(selectedRole)) {
            String regErr = Validator.validateRegNo(this, regNo);
            binding.tilRegNo.setError(regErr);
            if (regErr != null) hasError = true;

            if (selectedCertificateUri == null) {
                binding.tvCertificateError.setVisibility(View.VISIBLE);
                hasError = true;
            } else {
                binding.tvCertificateError.setVisibility(View.GONE);
            }
        }

        String passErr = Validator.validatePassword(this, password);
        binding.tilPassword.setError(passErr);
        if (passErr != null) hasError = true;

        String confirmErr = Validator.validateConfirmPassword(this, password, confirmPassword);
        binding.tilConfirmPassword.setError(confirmErr);
        if (confirmErr != null) hasError = true;

        if (hasError) {
            return;
        }

        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }

        User newUser = new User();
        newUser.setName(name);
        newUser.setEmail(email);
        newUser.setPhone(phone);
        newUser.setRole(selectedRole);
        newUser.setAddress("");
        newUser.setPhotoUrl("");
        newUser.setFcmToken("");
        newUser.setVerificationStatus(Constants.VERIFICATION_NONE);
        newUser.setVerificationBadge("");

        if (Constants.ROLE_DONOR.equals(selectedRole)) {
            boolean isBusiness = binding.chipDonorBusiness.isChecked();
            newUser.setDonorType(isBusiness ? Constants.DONOR_TYPE_BUSINESS : Constants.DONOR_TYPE_INDIVIDUAL);
            if (isBusiness) {
                String bizName = getTrimmedText(binding.etBusinessName.getText());
                String bizType = getTrimmedText(binding.actvBusinessType.getText());
                String bizAddr = getTrimmedText(binding.etBusinessAddress.getText());
                String bizDesc = getTrimmedText(binding.etBusinessDesc.getText());
                newUser.setBusinessName(bizName);
                newUser.setBusinessType(bizType.isEmpty() ? Constants.BUSINESS_TYPES[0] : bizType);
                newUser.setBusinessAddress(bizAddr);
                newUser.setBusinessDescription(bizDesc);
                newUser.setAddress(bizAddr);
            }
        } else {
            newUser.setDonorType("");
        }

        if (Constants.ROLE_NGO.equals(selectedRole)) {
            newUser.setRegNo(regNo);
            newUser.setVerificationStatus(Constants.VERIFICATION_PENDING);
        } else {
            newUser.setRegNo("");
            newUser.setCertificateUrl("");
        }

        Uri certToUpload = Constants.ROLE_NGO.equals(selectedRole) ? selectedCertificateUri : null;
        isSubmitting = true;
        binding.btnRegister.setEnabled(false);

        authViewModel.register(newUser, password, certToUpload)
                .observe(this, resource -> {
                    if (resource.status == Resource.Status.LOADING) {
                        showLoading(true);
                    } else if (resource.status == Resource.Status.SUCCESS) {
                        isSubmitting = false;
                        binding.btnRegister.setEnabled(true);
                        showLoading(false);
                        Toast.makeText(this, R.string.msg_register_success, Toast.LENGTH_LONG).show();
                        Intent intent = new Intent(this, LoginActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        startActivity(intent);
                        finish();
                    } else if (resource.status == Resource.Status.ERROR) {
                        isSubmitting = false;
                        binding.btnRegister.setEnabled(true);
                        showLoading(false);
                        DialogUtil.showErrorSnackbar(binding.getRoot(),
                                resource.message != null ? resource.message : getString(R.string.error_generic));
                    }
                });
    }

    private void showLoading(boolean show) {
        if (loadingDialog == null) {
            return;
        }
        if (show && !loadingDialog.isShowing() && !isFinishing()) {
            loadingDialog.show();
        } else if (!show && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
    }

    private String getTrimmedText(Editable editable) {
        return editable == null ? "" : editable.toString().trim();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_ROLE, selectedRole);
        outState.putParcelable(STATE_CERT_URI, selectedCertificateUri);
        outState.putParcelable(STATE_CAMERA_URI, pendingCameraUri);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (loadingDialog != null && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
    }
}
