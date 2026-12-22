package com.foodconnect.app.fragments;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.FragmentAdminOverviewBinding;
import com.foodconnect.app.models.AdminStats;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.viewmodels.AdminViewModel;

/**
 * Admin overview dashboard displaying live user and donation statistics plus quick navigation actions.
 */
public class AdminOverviewFragment extends Fragment {

    public interface AdminNavigationHost {
        void navigateToDrawerSection(int menuItemId);
    }

    private FragmentAdminOverviewBinding binding;
    private AdminViewModel adminViewModel;
    private AdminNavigationHost navigationHost;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        if (context instanceof AdminNavigationHost) {
            navigationHost = (AdminNavigationHost) context;
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAdminOverviewBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        adminViewModel = new ViewModelProvider(requireActivity()).get(AdminViewModel.class);

        binding.swipeRefresh.setColorSchemeResources(R.color.md_theme_primary);
        binding.swipeRefresh.setOnRefreshListener(() -> {
            if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            adminViewModel.refreshUsers();
            adminViewModel.refreshDonations();
            binding.swipeRefresh.setRefreshing(false);
        });

        DialogUtil.setSafeOnClickListener(binding.btnReviewNgos, v -> navigate(R.id.nav_admin_ngo_approvals));
        DialogUtil.setSafeOnClickListener(binding.cardRegisteredReceivers, v -> {
            adminViewModel.setRequestedUserFilter(AdminUsersFragment.FILTER_RECEIVERS);
            navigate(R.id.nav_admin_users);
        });
        DialogUtil.setSafeOnClickListener(binding.cardReceiversHelped, v -> {
            adminViewModel.setRequestedUserFilter(AdminUsersFragment.FILTER_RECEIVERS_HELPED);
            navigate(R.id.nav_admin_users);
        });
        DialogUtil.setSafeOnClickListener(binding.btnQuickImpact, v -> navigate(R.id.nav_admin_impact));
        DialogUtil.setSafeOnClickListener(binding.btnViewUrgentDonations, v -> {
            adminViewModel.setRequestedDonationFilter(AdminDonationsFragment.FILTER_URGENT_ACTIVE);
            navigate(R.id.nav_admin_donations);
        });
        DialogUtil.setSafeOnClickListener(binding.btnViewExpiredDonations, v -> {
            adminViewModel.setRequestedDonationFilter(AdminDonationsFragment.FILTER_EXPIRED_UNCOLLECTED);
            navigate(R.id.nav_admin_donations);
        });
        DialogUtil.setSafeOnClickListener(binding.btnQuickUsers, v -> navigate(R.id.nav_admin_users));
        DialogUtil.setSafeOnClickListener(binding.btnQuickBroadcast, v -> navigate(R.id.nav_admin_broadcast));
        DialogUtil.setSafeOnClickListener(binding.btnQuickDonations, v -> navigate(R.id.nav_admin_donations));
        DialogUtil.setSafeOnClickListener(binding.btnQuickReports, v -> navigate(R.id.nav_admin_reports));
        DialogUtil.setSafeOnClickListener(binding.btnQuickVerifications, v -> navigate(R.id.nav_admin_verifications));
        DialogUtil.setSafeOnClickListener(binding.btnQuickRequestsReviews, v -> navigate(R.id.nav_admin_requests_reviews));

        adminViewModel.getAdminStats().observe(getViewLifecycleOwner(), this::bindStats);
    }

    private void bindStats(AdminStats stats) {
        if (stats == null || binding == null) {
            return;
        }
        binding.tvStatTotalUsers.setText(String.valueOf(stats.getTotalUsers()));
        binding.tvStatDonors.setText(String.valueOf(stats.getTotalDonors()));
        binding.tvStatNgos.setText(String.valueOf(stats.getApprovedNgos()));
        binding.tvStatTotalDonations.setText(String.valueOf(stats.getTotalDonations()));
        binding.tvStatCompleted.setText(String.valueOf(stats.getCompletedDonations()));
        binding.tvStatPending.setText(String.valueOf(stats.getPendingDonations()));
        binding.tvStatRegisteredReceivers.setText(String.valueOf(stats.getTotalReceivers()));
        binding.tvStatReceiversHelped.setText(String.valueOf(stats.getReceiversHelped()));
        binding.tvExtendedStats.setText(getString(
                R.string.label_admin_stats_extended,
                stats.getIndividualDonors(),
                stats.getBusinessDonors(),
                stats.getApprovedNgos(),
                stats.getTotalReceivers(),
                stats.getPendingFoodRequests(),
                stats.getExpiredDonations()));
        binding.tvExpiryMonitorStats.setText(getString(
                R.string.label_admin_expiry_monitor,
                stats.getUrgentDonations(),
                stats.getExpiringSoonDonations(),
                stats.getCriticalDonations(),
                stats.getExpiredDonations(),
                stats.getUrgentDistributedDonations(),
                stats.getExpiredUncollectedDonations()));

        if (stats.getPendingNgos() > 0) {
            binding.tvPendingNgoBanner.setText(
                    getString(R.string.admin_pending_ngos_banner_format, stats.getPendingNgos()));
            binding.btnReviewNgos.setVisibility(View.VISIBLE);
        } else {
            binding.tvPendingNgoBanner.setText(R.string.admin_no_pending_ngos);
            binding.btnReviewNgos.setVisibility(View.GONE);
        }
    }

    private void navigate(int menuItemId) {
        if (navigationHost != null) {
            navigationHost.navigateToDrawerSection(menuItemId);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
