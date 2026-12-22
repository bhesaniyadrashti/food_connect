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
import com.foodconnect.app.adapters.AdminReviewAdapter;
import com.foodconnect.app.adapters.FoodRequestAdapter;
import com.foodconnect.app.databinding.FragmentAdminRequestsReviewsBinding;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.Review;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.viewmodels.AdminViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Admin fragment with two tabs: monitoring pending food requests and moderating ratings/reviews.
 */
public class AdminRequestsReviewsFragment extends Fragment {

    private static final int TAB_PENDING_REQUESTS = 0;
    private static final int TAB_REVIEWS = 1;

    private FragmentAdminRequestsReviewsBinding binding;
    private AdminViewModel adminViewModel;
    private FoodRequestAdapter requestAdapter;
    private AdminReviewAdapter reviewAdapter;
    private AlertDialog loadingDialog;

    private int activeTab = TAB_PENDING_REQUESTS;
    private List<FoodRequest> pendingRequests = Collections.emptyList();
    private List<Review> allReviews = Collections.emptyList();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAdminRequestsReviewsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        adminViewModel = new ViewModelProvider(requireActivity()).get(AdminViewModel.class);
        loadingDialog = DialogUtil.createLoadingDialog(requireActivity(), getString(R.string.loading_please_wait));

        requestAdapter = new FoodRequestAdapter(true, new FoodRequestAdapter.OnRequestActionListener() {
            @Override
            public void onItemClick(FoodRequest request) {
                if (request.getDonationId() != null) {
                    Intent intent = new Intent(requireContext(), DonorDonationDetailActivity.class);
                    intent.putExtra(Constants.EXTRA_DONATION_ID, request.getDonationId());
                    startActivity(intent);
                }
            }

            @Override public void onAccept(FoodRequest request) {}
            @Override public void onReject(FoodRequest request) {}
            @Override public void onSchedulePickup(FoodRequest request) {}
            @Override public void onMarkPickedUp(FoodRequest request) {}
            @Override public void onMarkHandedOver(FoodRequest request) {}
            @Override public void onConfirmReceived(FoodRequest request) {}
            @Override public void onMarkCompleted(FoodRequest request) {}
            @Override public void onCancel(FoodRequest request) {}
            @Override public void onRateCounterpart(FoodRequest request) {}
        });
        requestAdapter.setReadOnly(true);

        reviewAdapter = new AdminReviewAdapter(this::confirmDeleteReview);

        binding.rvMonitorItems.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvMonitorItems.setAdapter(requestAdapter);

        binding.tabLayoutMonitor.addTab(binding.tabLayoutMonitor.newTab().setText(R.string.tab_pending_requests_admin));
        binding.tabLayoutMonitor.addTab(binding.tabLayoutMonitor.newTab().setText(R.string.tab_review_moderation));
        binding.tabLayoutMonitor.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                activeTab = tab.getPosition();
                renderActiveTab();
            }

            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });

        binding.swipeRefresh.setColorSchemeResources(R.color.md_theme_primary);
        binding.swipeRefresh.setOnRefreshListener(() -> {
            if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            if (activeTab == TAB_PENDING_REQUESTS) {
                adminViewModel.refreshFoodRequests();
            } else {
                adminViewModel.refreshReviews();
            }
        });

        adminViewModel.getAllFoodRequests().observe(getViewLifecycleOwner(), res -> {
            if (res.status == Resource.Status.LOADING && activeTab == TAB_PENDING_REQUESTS) {
                binding.swipeRefresh.setRefreshing(true);
            } else if (res.status == Resource.Status.SUCCESS) {
                binding.swipeRefresh.setRefreshing(false);
                List<FoodRequest> all = res.data != null ? res.data : Collections.emptyList();
                List<FoodRequest> pending = new ArrayList<>();
                for (FoodRequest fr : all) {
                    String st = fr.getStatus();
                    if (Constants.REQ_STATUS_PENDING.equals(st)
                            || Constants.REQ_STATUS_HANDED_OVER.equals(st)
                            || Constants.REQ_STATUS_AWAITING_CONFIRMATION.equals(st)) {
                        pending.add(fr);
                    }
                }
                pendingRequests = pending;
                if (activeTab == TAB_PENDING_REQUESTS) {
                    renderActiveTab();
                }
            } else if (res.status == Resource.Status.ERROR) {
                binding.swipeRefresh.setRefreshing(false);
            }
        });

        adminViewModel.getAllReviews().observe(getViewLifecycleOwner(), res -> {
            if (res.status == Resource.Status.LOADING && activeTab == TAB_REVIEWS) {
                binding.swipeRefresh.setRefreshing(true);
            } else if (res.status == Resource.Status.SUCCESS) {
                binding.swipeRefresh.setRefreshing(false);
                allReviews = res.data != null ? res.data : Collections.emptyList();
                if (activeTab == TAB_REVIEWS) {
                    renderActiveTab();
                }
            } else if (res.status == Resource.Status.ERROR) {
                binding.swipeRefresh.setRefreshing(false);
            }
        });
    }

    private void renderActiveTab() {
        if (activeTab == TAB_PENDING_REQUESTS) {
            binding.rvMonitorItems.setAdapter(requestAdapter);
            requestAdapter.submitList(pendingRequests);
            binding.tvEmptyMonitor.setText(R.string.empty_pending_requests_admin);
            binding.tvEmptyMonitor.setVisibility(pendingRequests.isEmpty() ? View.VISIBLE : View.GONE);
        } else {
            binding.rvMonitorItems.setAdapter(reviewAdapter);
            reviewAdapter.setItems(allReviews);
            binding.tvEmptyMonitor.setText(R.string.empty_reviews_admin);
            binding.tvEmptyMonitor.setVisibility(allReviews.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    private void confirmDeleteReview(Review review) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_delete_review_title)
                .setMessage(R.string.dialog_delete_review_body)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.btn_delete, (d, w) -> {
                    if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                        return;
                    }
                    adminViewModel.deleteReview(review).observe(getViewLifecycleOwner(), res -> {
                        if (res.status == Resource.Status.LOADING) {
                            showLoading(true);
                        } else {
                            showLoading(false);
                            if (res.status == Resource.Status.SUCCESS) {
                                DialogUtil.showSuccessSnackbar(binding.getRoot(), getString(R.string.msg_review_deleted));
                            } else if (res.status == Resource.Status.ERROR) {
                                DialogUtil.showErrorSnackbar(binding.getRoot(),
                                        res.message != null ? res.message : getString(R.string.error_generic));
                            }
                        }
                    });
                })
                .show();
    }

    private void showLoading(boolean show) {
        if (loadingDialog == null) return;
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
