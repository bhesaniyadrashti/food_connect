package com.foodconnect.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ActivityLoginBinding;
import com.foodconnect.app.repositories.AuthRepository;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.PreferenceManager;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.utils.RoleRouter;
import com.foodconnect.app.utils.Validator;
import com.foodconnect.app.viewmodels.AuthViewModel;
import com.google.android.material.snackbar.Snackbar;

/**
 * Login screen supporting email verification checks and role-based dashboard routing.
 */
public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private AuthViewModel authViewModel;
    private PreferenceManager preferenceManager;
    private AlertDialog loadingDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        preferenceManager = new PreferenceManager(this);
        loadingDialog = DialogUtil.createLoadingDialog(this, getString(R.string.loading_signing_in));

        DialogUtil.clearErrorOnType(binding.tilEmail, binding.etEmail);
        DialogUtil.clearErrorOnType(binding.tilPassword, binding.etPassword);

        DialogUtil.setSafeOnClickListener(binding.btnLogin, v -> attemptLogin());
        DialogUtil.setSafeOnClickListener(binding.tvForgotPassword, v ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)));
        DialogUtil.setSafeOnClickListener(binding.tvSignUp, v ->
                startActivity(new Intent(this, RegisterActivity.class)));
    }

    private void attemptLogin() {
        String email = getText(binding.etEmail.getText());
        String password = getText(binding.etPassword.getText());

        String emailError = Validator.validateEmail(this, email);
        String passwordError = Validator.validateLoginPassword(this, password);

        binding.tilEmail.setError(emailError);
        binding.tilPassword.setError(passwordError);

        if (emailError != null || passwordError != null) {
            return;
        }

        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }

        authViewModel.login(email, password).observe(this, resource -> {
            if (resource.status == Resource.Status.LOADING) {
                showLoading(true);
            } else if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                showLoading(false);
                RoleRouter.navigateForUser(this, resource.data, preferenceManager);
            } else if (resource.status == Resource.Status.ERROR) {
                showLoading(false);
                handleLoginError(resource.message, email, password);
            }
        });
    }

    private void handleLoginError(String errorCodeOrMessage, String email, String password) {
        if (AuthRepository.ERR_EMAIL_NOT_VERIFIED.equals(errorCodeOrMessage)) {
            Snackbar.make(binding.getRoot(), R.string.error_email_not_verified, Snackbar.LENGTH_LONG)
                    .setAction(R.string.btn_resend_verification, v -> resendVerification(email, password))
                    .show();
        } else if (AuthRepository.ERR_PROFILE_MISSING.equals(errorCodeOrMessage)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_profile_missing));
        } else {
            String message = errorCodeOrMessage != null ? errorCodeOrMessage : getString(R.string.error_generic);
            DialogUtil.showErrorSnackbar(binding.getRoot(), message);
        }
    }

    private void resendVerification(String email, String password) {
        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }
        authViewModel.resendVerificationEmail(email, password).observe(this, resource -> {
            if (resource.status == Resource.Status.LOADING) {
                showLoading(true);
            } else if (resource.status == Resource.Status.SUCCESS) {
                showLoading(false);
                Toast.makeText(this, R.string.msg_verification_sent, Toast.LENGTH_LONG).show();
            } else if (resource.status == Resource.Status.ERROR) {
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

    private String getText(Editable editable) {
        return editable == null ? "" : editable.toString().trim();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (loadingDialog != null && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
    }
}
