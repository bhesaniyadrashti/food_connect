package com.foodconnect.app.activities;

import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ActivityDonorDashboardBinding;
import com.foodconnect.app.fragments.DonorDonationListFragment;
import com.foodconnect.app.fragments.DonorDonationsFragment;
import com.foodconnect.app.fragments.ProfileFragment;
import com.foodconnect.app.services.ExpiryMonitorJobService;
import com.foodconnect.app.utils.NotificationHelper;

/**
 * Main Donor dashboard with Bottom Navigation switching between Donations, History, and Profile.
 */
public class DonorDashboardActivity extends AppCompatActivity {

    private static final String STATE_SELECTED_NAV = "state_donor_selected_nav";

    private ActivityDonorDashboardBinding binding;
    private int selectedNavItemId = R.id.nav_donor_donations;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted ->
                    NotificationHelper.handleNotificationPermissionResult(
                            this, binding.getRoot(), Boolean.TRUE.equals(granted)));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDonorDashboardBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        NotificationHelper.initDashboardNotifications(
                this, binding.toolbar, notificationPermissionLauncher);
        ExpiryMonitorJobService.schedulePeriodicCheck(this);

        if (savedInstanceState != null) {
            selectedNavItemId = savedInstanceState.getInt(STATE_SELECTED_NAV, R.id.nav_donor_donations);
            updateToolbarTitle(selectedNavItemId);
        } else {
            switchFragment(new DonorDonationsFragment(), R.id.nav_donor_donations);
        }

        binding.bottomNavDonor.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == selectedNavItemId
                    && getSupportFragmentManager().findFragmentById(R.id.donorNavHostContainer) != null) {
                return true;
            }
            if (itemId == R.id.nav_donor_donations) {
                switchFragment(new DonorDonationsFragment(), itemId);
                return true;
            } else if (itemId == R.id.nav_donor_history) {
                switchFragment(
                        DonorDonationListFragment.newInstance(DonorDonationListFragment.MODE_HISTORY),
                        itemId
                );
                return true;
            } else if (itemId == R.id.nav_donor_profile) {
                switchFragment(new ProfileFragment(), itemId);
                return true;
            }
            return false;
        });
    }

    private void switchFragment(Fragment fragment, int navItemId) {
        selectedNavItemId = navItemId;
        updateToolbarTitle(navItemId);
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.donorNavHostContainer, fragment)
                .commit();
    }

    private void updateToolbarTitle(int navItemId) {
        if (navItemId == R.id.nav_donor_history) {
            binding.toolbar.setTitle(R.string.nav_history);
        } else if (navItemId == R.id.nav_donor_profile) {
            binding.toolbar.setTitle(R.string.title_profile);
        } else {
            binding.toolbar.setTitle(R.string.donor_dashboard_title);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SELECTED_NAV, selectedNavItemId);
    }
}
