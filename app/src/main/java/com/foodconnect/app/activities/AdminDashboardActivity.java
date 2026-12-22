package com.foodconnect.app.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ActivityAdminDashboardBinding;
import com.foodconnect.app.fragments.AdminBroadcastFragment;
import com.foodconnect.app.fragments.AdminDemoDataFragment;
import com.foodconnect.app.fragments.AdminDonationsFragment;
import com.foodconnect.app.fragments.AdminNgoApprovalsFragment;
import com.foodconnect.app.fragments.AdminOverviewFragment;
import com.foodconnect.app.fragments.AdminReportsFragment;
import com.foodconnect.app.fragments.AdminRequestsReviewsFragment;
import com.foodconnect.app.fragments.AdminUsersFragment;
import com.foodconnect.app.fragments.AdminVerificationsFragment;
import com.foodconnect.app.fragments.ImpactDashboardFragment;
import com.foodconnect.app.fragments.ProfileFragment;
import com.foodconnect.app.services.ExpiryMonitorJobService;
import com.foodconnect.app.utils.NotificationHelper;
import com.foodconnect.app.utils.PreferenceManager;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.utils.RoleRouter;
import com.foodconnect.app.viewmodels.AuthViewModel;

/**
 * Main Admin dashboard hosting a Material Navigation Drawer across Overview, NGO Approvals,
 * User Management, All Donations, Broadcast Notifications, User Reports, and Profile.
 */
public class AdminDashboardActivity extends AppCompatActivity
        implements AdminOverviewFragment.AdminNavigationHost {

    private static final String STATE_SELECTED_DRAWER = "state_admin_selected_drawer";

    private ActivityAdminDashboardBinding binding;
    private AuthViewModel authViewModel;
    private PreferenceManager preferenceManager;
    private ActionBarDrawerToggle drawerToggle;
    private int selectedMenuItemId = R.id.nav_admin_overview;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted ->
                    NotificationHelper.handleNotificationPermissionResult(
                            this, binding.getRoot(), Boolean.TRUE.equals(granted)));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAdminDashboardBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        preferenceManager = new PreferenceManager(this);

        setupDrawer();
        NotificationHelper.initDashboardNotifications(
                this, binding.toolbar, notificationPermissionLauncher);
        ExpiryMonitorJobService.schedulePeriodicCheck(this);
        populateDrawerHeader();
        registerBackCallback();

        if (savedInstanceState != null) {
            selectedMenuItemId = savedInstanceState.getInt(STATE_SELECTED_DRAWER, R.id.nav_admin_overview);
            updateTitleForMenu(selectedMenuItemId);
            binding.navViewAdmin.setCheckedItem(selectedMenuItemId);
        } else {
            navigateToDrawerSection(R.id.nav_admin_overview);
        }
    }

    private void setupDrawer() {
        drawerToggle = new ActionBarDrawerToggle(
                this,
                binding.drawerLayoutAdmin,
                binding.toolbar,
                R.string.admin_dashboard_title,
                R.string.admin_dashboard_title
        );
        drawerToggle.getDrawerArrowDrawable().setColor(getColor(R.color.md_theme_onPrimary));
        binding.drawerLayoutAdmin.addDrawerListener(drawerToggle);
        drawerToggle.syncState();

        binding.navViewAdmin.setNavigationItemSelectedListener(item -> {
            int itemId = item.getItemId();
            binding.drawerLayoutAdmin.closeDrawer(GravityCompat.START);

            if (itemId == R.id.nav_admin_logout) {
                RoleRouter.confirmAndLogout(this, authViewModel, preferenceManager);
                return false;
            }
            navigateToDrawerSection(itemId);
            return true;
        });
    }

    private void populateDrawerHeader() {
        View headerView = binding.navViewAdmin.getHeaderView(0);
        if (headerView == null) {
            return;
        }
        TextView tvName = headerView.findViewById(R.id.tvHeaderAdminName);
        TextView tvEmail = headerView.findViewById(R.id.tvHeaderAdminEmail);

        authViewModel.fetchCurrentUserProfile().observe(this, res -> {
            if (res.status == Resource.Status.SUCCESS && res.data != null) {
                if (tvName != null) {
                    tvName.setText(res.data.getName());
                }
                if (tvEmail != null) {
                    tvEmail.setText(res.data.getEmail());
                }
            }
        });
    }

    private void registerBackCallback() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (binding.drawerLayoutAdmin.isDrawerOpen(GravityCompat.START)) {
                    binding.drawerLayoutAdmin.closeDrawer(GravityCompat.START);
                } else if (selectedMenuItemId != R.id.nav_admin_overview) {
                    navigateToDrawerSection(R.id.nav_admin_overview);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    @Override
    public void navigateToDrawerSection(int menuItemId) {
        if (menuItemId == selectedMenuItemId
                && getSupportFragmentManager().findFragmentById(R.id.adminNavHostContainer) != null) {
            binding.navViewAdmin.setCheckedItem(menuItemId);
            return;
        }

        Fragment target;
        if (menuItemId == R.id.nav_admin_impact) {
            target = new ImpactDashboardFragment();
        } else if (menuItemId == R.id.nav_admin_ngo_approvals) {
            target = new AdminNgoApprovalsFragment();
        } else if (menuItemId == R.id.nav_admin_verifications) {
            target = new AdminVerificationsFragment();
        } else if (menuItemId == R.id.nav_admin_users) {
            target = new AdminUsersFragment();
        } else if (menuItemId == R.id.nav_admin_donations) {
            target = new AdminDonationsFragment();
        } else if (menuItemId == R.id.nav_admin_requests_reviews) {
            target = new AdminRequestsReviewsFragment();
        } else if (menuItemId == R.id.nav_admin_broadcast) {
            target = new AdminBroadcastFragment();
        } else if (menuItemId == R.id.nav_admin_reports) {
            target = new AdminReportsFragment();
        } else if (menuItemId == R.id.nav_admin_demo_data) {
            target = new AdminDemoDataFragment();
        } else if (menuItemId == R.id.nav_admin_profile) {
            target = new ProfileFragment();
        } else {
            menuItemId = R.id.nav_admin_overview;
            target = new AdminOverviewFragment();
        }

        selectedMenuItemId = menuItemId;
        binding.navViewAdmin.setCheckedItem(menuItemId);
        updateTitleForMenu(menuItemId);

        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.adminNavHostContainer, target)
                .commit();
    }

    private void updateTitleForMenu(int menuItemId) {
        if (menuItemId == R.id.nav_admin_impact) {
            binding.toolbar.setTitle(R.string.title_impact_dashboard);
        } else if (menuItemId == R.id.nav_admin_ngo_approvals) {
            binding.toolbar.setTitle(R.string.nav_admin_ngo_approvals);
        } else if (menuItemId == R.id.nav_admin_verifications) {
            binding.toolbar.setTitle(R.string.title_admin_verifications);
        } else if (menuItemId == R.id.nav_admin_users) {
            binding.toolbar.setTitle(R.string.nav_admin_users);
        } else if (menuItemId == R.id.nav_admin_donations) {
            binding.toolbar.setTitle(R.string.nav_admin_donations);
        } else if (menuItemId == R.id.nav_admin_requests_reviews) {
            binding.toolbar.setTitle(R.string.title_admin_requests_reviews);
        } else if (menuItemId == R.id.nav_admin_broadcast) {
            binding.toolbar.setTitle(R.string.nav_admin_broadcast);
        } else if (menuItemId == R.id.nav_admin_reports) {
            binding.toolbar.setTitle(R.string.nav_admin_reports);
        } else if (menuItemId == R.id.nav_admin_demo_data) {
            binding.toolbar.setTitle(R.string.title_admin_demo_data);
        } else if (menuItemId == R.id.nav_admin_profile) {
            binding.toolbar.setTitle(R.string.title_profile);
        } else {
            binding.toolbar.setTitle(R.string.admin_dashboard_title);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SELECTED_DRAWER, selectedMenuItemId);
    }
}
