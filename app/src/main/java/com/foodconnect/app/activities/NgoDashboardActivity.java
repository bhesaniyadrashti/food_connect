package com.foodconnect.app.activities;

import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ActivityNgoDashboardBinding;
import com.foodconnect.app.fragments.NgoNearbyFragment;
import com.foodconnect.app.fragments.NgoPickupsFragment;
import com.foodconnect.app.fragments.ProfileFragment;
import com.foodconnect.app.services.ExpiryMonitorJobService;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.NotificationHelper;
import com.foodconnect.app.utils.PreferenceManager;

/**
 * Main NGO / Receiver dashboard with Bottom Navigation switching between Nearby Donations, My Pickups, and Profile.
 */
public class NgoDashboardActivity extends AppCompatActivity {

    private static final String STATE_SELECTED_NAV = "state_ngo_selected_nav";

    private ActivityNgoDashboardBinding binding;
    private PreferenceManager preferenceManager;
    private int selectedNavItemId = R.id.nav_ngo_nearby;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted ->
                    NotificationHelper.handleNotificationPermissionResult(
                            this, binding.getRoot(), Boolean.TRUE.equals(granted)));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityNgoDashboardBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        preferenceManager = new PreferenceManager(this);

        NotificationHelper.initDashboardNotifications(
                this, binding.toolbar, notificationPermissionLauncher);
        ExpiryMonitorJobService.schedulePeriodicCheck(this);

        if (savedInstanceState != null) {
            selectedNavItemId = savedInstanceState.getInt(STATE_SELECTED_NAV, R.id.nav_ngo_nearby);
            updateToolbarTitle(selectedNavItemId);
        } else {
            switchFragment(new NgoNearbyFragment(), R.id.nav_ngo_nearby);
        }

        binding.bottomNavNgo.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == selectedNavItemId
                    && getSupportFragmentManager().findFragmentById(R.id.ngoNavHostContainer) != null) {
                return true;
            }
            if (itemId == R.id.nav_ngo_nearby) {
                switchFragment(new NgoNearbyFragment(), itemId);
                return true;
            } else if (itemId == R.id.nav_ngo_pickups) {
                switchFragment(new NgoPickupsFragment(), itemId);
                return true;
            } else if (itemId == R.id.nav_ngo_profile) {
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
                .replace(R.id.ngoNavHostContainer, fragment)
                .commit();
    }

    private void updateToolbarTitle(int navItemId) {
        if (navItemId == R.id.nav_ngo_pickups) {
            binding.toolbar.setTitle(R.string.nav_my_pickups);
        } else if (navItemId == R.id.nav_ngo_profile) {
            binding.toolbar.setTitle(R.string.title_profile);
        } else {
            boolean isReceiver = Constants.ROLE_RECEIVER.equals(preferenceManager.getCachedRole());
            binding.toolbar.setTitle(isReceiver ? R.string.receiver_dashboard_title : R.string.ngo_dashboard_title);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SELECTED_NAV, selectedNavItemId);
    }
}
