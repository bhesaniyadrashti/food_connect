package com.foodconnect.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ActivityPendingApprovalBinding;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.PreferenceManager;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.utils.RoleRouter;
import com.foodconnect.app.viewmodels.AuthViewModel;

/**
 * Holding screen shown to NGOs awaiting administrator approval or to blocked users.
 */
public class PendingApprovalActivity extends AppCompatActivity {

    private ActivityPendingApprovalBinding binding;
    private AuthViewModel authViewModel;
    private PreferenceManager preferenceManager;
    private AlertDialog loadingDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityPendingApprovalBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        preferenceManager = new PreferenceManager(this);
        loadingDialog = DialogUtil.createLoadingDialog(this, getString(R.string.loading_please_wait));

        String state = getIntent().getStringExtra(Constants.EXTRA_ACCOUNT_STATE);
        if (Constants.STATE_BLOCKED.equals(state)) {
            binding.tvStatusTitle.setText(R.string.blocked_title);
            binding.tvStatusSubtitle.setText(R.string.blocked_subtitle);
            binding.btnRefreshStatus.setVisibility(View.GONE);
        } else if (Constants.STATE_REJECTED_NGO.equals(state)) {
            binding.tvStatusTitle.setText(R.string.rejected_title);
            String reason = getIntent().getStringExtra(Constants.EXTRA_REJECTION_REASON);
            if (reason != null && !reason.trim().isEmpty()) {
                binding.tvStatusSubtitle.setText(getString(R.string.rejected_reason_format, reason.trim()));
            } else {
                binding.tvStatusSubtitle.setText(R.string.rejected_subtitle_default);
            }
            binding.btnRefreshStatus.setVisibility(View.VISIBLE);
        } else {
            binding.tvStatusTitle.setText(R.string.pending_title);
            binding.tvStatusSubtitle.setText(R.string.pending_subtitle);
            binding.btnRefreshStatus.setVisibility(View.VISIBLE);
        }

        DialogUtil.setSafeOnClickListener(binding.btnRefreshStatus, v -> refreshAccountStatus());
        DialogUtil.setSafeOnClickListener(binding.btnLogout, v -> {
            authViewModel.logout();
            preferenceManager.clearSessionData();
            RoleRouter.openCleared(this, new Intent(this, LoginActivity.class));
        });
    }

    private void refreshAccountStatus() {
        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }

        authViewModel.fetchCurrentUserProfile().observe(this, resource -> {
            if (resource.status == Resource.Status.LOADING) {
                if (!loadingDialog.isShowing() && !isFinishing()) {
                    loadingDialog.show();
                }
            } else {
                if (loadingDialog.isShowing()) {
                    loadingDialog.dismiss();
                }
                if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                    if (resource.data.isBlocked() ||
                            (Constants.ROLE_NGO.equals(resource.data.getRole()) && !resource.data.isApproved())) {
                        Toast.makeText(this, R.string.msg_still_pending, Toast.LENGTH_SHORT).show();
                    }
                    if (!resource.data.isBlocked() && resource.data.isApproved()) {
                        RoleRouter.navigateForUser(this, resource.data, preferenceManager);
                    } else if (resource.data.isBlocked()) {
                        RoleRouter.navigateForUser(this, resource.data, preferenceManager);
                    }
                } else if (resource.status == Resource.Status.ERROR) {
                    DialogUtil.showErrorSnackbar(binding.getRoot(),
                            resource.message != null ? resource.message : getString(R.string.error_generic));
                }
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
