package com.foodconnect.app.activities;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ActivityForgotPasswordBinding;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.utils.Validator;
import com.foodconnect.app.viewmodels.AuthViewModel;

/**
 * Allows registered users to request a Firebase password reset email.
 */
public class ForgotPasswordActivity extends AppCompatActivity {

    private ActivityForgotPasswordBinding binding;
    private AuthViewModel authViewModel;
    private AlertDialog loadingDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityForgotPasswordBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        loadingDialog = DialogUtil.createLoadingDialog(this, getString(R.string.loading_sending_reset));

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnBackToLogin.setOnClickListener(v -> finish());

        binding.etEmail.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                binding.tilEmail.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        DialogUtil.setSafeOnClickListener(binding.btnSendReset, v -> sendResetLink());
    }

    private void sendResetLink() {
        String email = binding.etEmail.getText() == null
                ? "" : binding.etEmail.getText().toString().trim();

        String emailErr = Validator.validateEmail(this, email);
        binding.tilEmail.setError(emailErr);
        if (emailErr != null) {
            return;
        }

        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }

        authViewModel.sendPasswordResetEmail(email).observe(this, resource -> {
            if (resource.status == Resource.Status.LOADING) {
                showLoading(true);
            } else if (resource.status == Resource.Status.SUCCESS) {
                showLoading(false);
                Toast.makeText(this, R.string.msg_reset_email_sent, Toast.LENGTH_LONG).show();
                finish();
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

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (loadingDialog != null && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
    }
}
