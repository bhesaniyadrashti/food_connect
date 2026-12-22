package com.foodconnect.app.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.foodconnect.app.R;
import com.foodconnect.app.activities.DonorDonationDetailActivity;
import com.foodconnect.app.adapters.AdminDonationAdapter;
import com.foodconnect.app.databinding.FragmentAdminDonationsBinding;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.DonorActionHelper;
import com.foodconnect.app.utils.ExpiryClassifier;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.viewmodels.AdminViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Admin screen to inspect and moderate all donations across the platform.
 */
public class AdminDonationsFragment extends Fragment implements AdminDonationAdapter.OnDonationAdminActionListener {

    public static final String FILTER_URGENT_ACTIVE = "URGENT_ACTIVE";
    public static final String FILTER_EXPIRED_UNCOLLECTED = "EXPIRED_UNCOLLECTED";

    private FragmentAdminDonationsBinding binding;
    private AdminViewModel adminViewModel;
    private AdminDonationAdapter adapter;
    private AlertDialog loadingDialog;

    private String statusFilter = "";
    private List<Donation> allDonations = Collections.emptyList();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAdminDonationsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        adminViewModel = new ViewModelProvider(requireActivity()).get(AdminViewModel.class);
        loadingDialog = DialogUtil.createLoadingDialog(requireActivity(), getString(R.string.loading_please_wait));

        adapter = new AdminDonationAdapter(this);
        binding.recyclerDonations.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerDonations.setAdapter(adapter);

        binding.swipeRefresh.setColorSchemeResources(R.color.md_theme_primary);
        binding.swipeRefresh.setOnRefreshListener(() -> {
            if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            adminViewModel.refreshDonations();
        });

        binding.chipGroupDonationStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipStatusAvailable)) {
                statusFilter = Constants.STATUS_AVAILABLE;
            } else if (checkedIds.contains(R.id.chipStatusAccepted)) {
                statusFilter = Constants.STATUS_ACCEPTED;
            } else if (checkedIds.contains(R.id.chipStatusPickedUp)) {
                statusFilter = Constants.STATUS_PICKED_UP;
            } else if (checkedIds.contains(R.id.chipStatusCompleted)) {
                statusFilter = Constants.STATUS_COMPLETED;
            } else if (checkedIds.contains(R.id.chipStatusUrgentSoon)) {
                statusFilter = FILTER_URGENT_ACTIVE;
            } else if (checkedIds.contains(R.id.chipStatusExpiredUncollected)) {
                statusFilter = FILTER_EXPIRED_UNCOLLECTED;
            } else if (checkedIds.contains(R.id.chipStatusExpired)) {
                statusFilter = "PAST_INACTIVE";
            } else {
                statusFilter = "";
            }
            applyFilter();
        });

        String requestedFilter = adminViewModel.consumeRequestedDonationFilter();
        if (FILTER_URGENT_ACTIVE.equals(requestedFilter)) {
            binding.chipStatusUrgentSoon.setChecked(true);
            statusFilter = FILTER_URGENT_ACTIVE;
        } else if (FILTER_EXPIRED_UNCOLLECTED.equals(requestedFilter)) {
            binding.chipStatusExpiredUncollected.setChecked(true);
            statusFilter = FILTER_EXPIRED_UNCOLLECTED;
        }

        adminViewModel.getUserMap().observe(getViewLifecycleOwner(), map -> adapter.setUserMap(map));
        adminViewModel.getAllDonations().observe(getViewLifecycleOwner(), res -> {
            if (res.status == Resource.Status.LOADING) {
                binding.swipeRefresh.setRefreshing(true);
            } else if (res.status == Resource.Status.SUCCESS) {
                binding.swipeRefresh.setRefreshing(false);
                allDonations = res.data != null ? res.data : Collections.emptyList();
                applyFilter();
            } else if (res.status == Resource.Status.ERROR) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        res.message != null ? res.message : getString(R.string.error_generic));
            }
        });
    }

    private void applyFilter() {
        List<Donation> filtered = new ArrayList<>();
        long nowMs = System.currentTimeMillis();
        for (Donation d : allDonations) {
            if (statusFilter.isEmpty()) {
                filtered.add(d);
            } else if (FILTER_URGENT_ACTIVE.equals(statusFilter)) {
                if (ExpiryClassifier.isEligibleActive(d, nowMs)) {
                    String tier = ExpiryClassifier.classify(d, nowMs);
                    if (ExpiryClassifier.TIER_CRITICAL.equals(tier)
                            || ExpiryClassifier.TIER_URGENT.equals(tier)
                            || ExpiryClassifier.TIER_EXPIRING_SOON.equals(tier)) {
                        filtered.add(d);
                    }
                }
            } else if (FILTER_EXPIRED_UNCOLLECTED.equals(statusFilter)) {
                String tier = ExpiryClassifier.classify(d, nowMs);
                boolean isExp = Constants.STATUS_EXPIRED.equals(d.getStatus())
                        || (!Constants.STATUS_COMPLETED.equals(d.getStatus())
                        && !Constants.STATUS_CANCELLED.equals(d.getStatus())
                        && ExpiryClassifier.TIER_EXPIRED.equals(tier));
                if (isExp && d.getCompletedQuantity() == 0) {
                    filtered.add(d);
                }
            } else if ("PAST_INACTIVE".equals(statusFilter)) {
                if (Constants.STATUS_EXPIRED.equals(d.getStatus())
                        || Constants.STATUS_CANCELLED.equals(d.getStatus())) {
                    filtered.add(d);
                }
            } else if (statusFilter.equals(d.getStatus())) {
                filtered.add(d);
            }
        }
        adapter.submitList(filtered);
        binding.layoutEmptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onOpenDetail(Donation donation) {
        Intent intent = new Intent(requireContext(), DonorDonationDetailActivity.class);
        intent.putExtra(Constants.EXTRA_DONATION_ID, donation.getId());
        startActivity(intent);
    }

    @Override
    public void onCancelDonation(Donation donation) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_admin_cancel_donation_title)
                .setMessage(getString(R.string.dialog_admin_cancel_donation_body, donation.getTitle()))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> {
                    if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                        return;
                    }
                    adminViewModel.cancelDonation(donation.getId()).observe(getViewLifecycleOwner(), res -> {
                        if (res.status == Resource.Status.LOADING) {
                            showLoading(true);
                        } else {
                            showLoading(false);
                            if (res.status == Resource.Status.SUCCESS) {
                                DialogUtil.showSuccessSnackbar(
                                        binding.getRoot(), getString(R.string.msg_donation_cancelled_admin));
                            } else if (res.status == Resource.Status.ERROR) {
                                DialogUtil.showErrorSnackbar(binding.getRoot(),
                                        res.message != null ? res.message : getString(R.string.error_generic));
                            }
                        }
                    });
                })
                .show();
    }

    @Override
    public void onDeleteDonation(Donation donation) {
        DonorActionHelper.showDeleteConfirmDialog(requireContext(), () -> {
            if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            adminViewModel.deleteDonation(donation.getId()).observe(getViewLifecycleOwner(), res -> {
                if (res.status == Resource.Status.LOADING) {
                    showLoading(true);
                } else {
                    showLoading(false);
                    if (res.status == Resource.Status.SUCCESS) {
                        DialogUtil.showSuccessSnackbar(binding.getRoot(), getString(R.string.msg_donation_deleted));
                    } else if (res.status == Resource.Status.ERROR) {
                        DialogUtil.showErrorSnackbar(binding.getRoot(),
                                res.message != null ? res.message : getString(R.string.error_generic));
                    }
                }
            });
        });
    }

    private void showLoading(boolean show) {
        if (loadingDialog == null) {
            return;
        }
        if (show && !loadingDialog.isShowing() && isAdded()) {
            loadingDialog.show();
        } else if (!show && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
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
