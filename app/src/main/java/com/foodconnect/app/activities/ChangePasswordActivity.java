package com.foodconnect.app.activities;

import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ActivityChangePasswordBinding;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.utils.Validator;
import com.foodconnect.app.viewmodels.ProfileViewModel;

/**
 * Allows an authenticated user to change their password after verifying their current password.
 */
public class ChangePasswordActivity extends AppCompatActivity {

    private ActivityChangePasswordBinding binding;
    private ProfileViewModel profileViewModel;
    private AlertDialog loadingDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityChangePasswordBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        profileViewModel = new ViewModelProvider(this).get(ProfileViewModel.class);
        loadingDialog = DialogUtil.createLoadingDialog(this, getString(R.string.loading_updating_password));

        binding.toolbar.setNavigationOnClickListener(v -> finish());

        DialogUtil.clearErrorOnType(binding.tilCurrentPassword, binding.etCurrentPassword);
        DialogUtil.clearErrorOnType(binding.tilNewPassword, binding.etNewPassword);
        DialogUtil.clearErrorOnType(binding.tilConfirmNewPassword, binding.etConfirmNewPassword);

        DialogUtil.setSafeOnClickListener(binding.btnUpdatePassword, v -> attemptPasswordChange());
    }

    private void attemptPasswordChange() {
        String currentPass = binding.etCurrentPassword.getText() == null
                ? "" : binding.etCurrentPassword.getText().toString();
        String newPass = binding.etNewPassword.getText() == null
                ? "" : binding.etNewPassword.getText().toString();
        String confirmPass = binding.etConfirmNewPassword.getText() == null
                ? "" : binding.etConfirmNewPassword.getText().toString();

        String currentErr = currentPass.isEmpty()
                ? getString(R.string.error_current_password_required)
                : null;
        String newErr = Validator.validatePassword(this, newPass);
        if (newErr == null && newPass.equals(currentPass)) {
            newErr = getString(R.string.error_new_password_same);
        }
        String confirmErr = Validator.validateConfirmPassword(this, newPass, confirmPass);

        binding.tilCurrentPassword.setError(currentErr);
        binding.tilNewPassword.setError(newErr);
        binding.tilConfirmNewPassword.setError(confirmErr);

        if (currentErr != null || newErr != null || confirmErr != null) {
            return;
        }

        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }

        profileViewModel.changePassword(currentPass, newPass).observe(this, resource -> {
            if (resource.status == Resource.Status.LOADING) {
                if (!loadingDialog.isShowing() && !isFinishing()) {
                    loadingDialog.show();
                }
            } else if (resource.status == Resource.Status.SUCCESS) {
                if (loadingDialog.isShowing()) {
                    loadingDialog.dismiss();
                }
                Toast.makeText(this, R.string.msg_password_updated, Toast.LENGTH_LONG).show();
                finish();
            } else if (resource.status == Resource.Status.ERROR) {
                if (loadingDialog.isShowing()) {
                    loadingDialog.dismiss();
                }
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        resource.message != null ? resource.message : getString(R.string.error_generic));
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (loadingDialog != null && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
    }
}
