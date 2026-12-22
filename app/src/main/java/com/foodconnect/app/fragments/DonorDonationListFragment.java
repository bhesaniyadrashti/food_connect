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
import com.foodconnect.app.activities.AddEditDonationActivity;
import com.foodconnect.app.activities.DonorDonationDetailActivity;
import com.foodconnect.app.adapters.DonorDonationAdapter;
import com.foodconnect.app.databinding.FragmentDonationListBinding;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.DonorActionHelper;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.viewmodels.DonorViewModel;

import java.util.ArrayList;
import java.util.List;

/**
 * Filtered list fragment displaying Donor donations across all 7 status sections and full History.
 */
public class DonorDonationListFragment extends Fragment implements DonorDonationAdapter.OnDonationActionListener {

    public static final String MODE_ACTIVE = "ACTIVE";
    public static final String MODE_PENDING_REQUESTS = "PENDING_REQUESTS";
    public static final String MODE_ACCEPTED = "ACCEPTED";
    public static final String MODE_PARTIALLY_ACCEPTED = "PARTIALLY_ACCEPTED";
    public static final String MODE_COMPLETED = "COMPLETED";
    public static final String MODE_EXPIRED = "EXPIRED";
    public static final String MODE_CANCELLED = "CANCELLED";
    public static final String MODE_HISTORY = "HISTORY";
    private static final String ARG_MODE = "arg_mode";

    private FragmentDonationListBinding binding;
    private DonorViewModel donorViewModel;
    private DonorDonationAdapter adapter;
    private AlertDialog loadingDialog;
    private String mode = MODE_ACTIVE;

    public static DonorDonationListFragment newInstance(String mode) {
        DonorDonationListFragment fragment = new DonorDonationListFragment();
        Bundle args = new Bundle();
        args.putString(ARG_MODE, mode);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            mode = getArguments().getString(ARG_MODE, MODE_ACTIVE);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDonationListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        donorViewModel = new ViewModelProvider(requireActivity()).get(DonorViewModel.class);
        loadingDialog = DialogUtil.createLoadingDialog(requireActivity(), getString(R.string.loading_please_wait));

        adapter = new DonorDonationAdapter(this);
        binding.recyclerDonations.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerDonations.setAdapter(adapter);

        binding.swipeRefresh.setColorSchemeResources(R.color.md_theme_primary);
        binding.swipeRefresh.setOnRefreshListener(() -> {
            if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            donorViewModel.refreshMyDonations();
        });

        observeDonations();
    }

    private void observeDonations() {
        donorViewModel.getMyDonations().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.LOADING) {
                binding.swipeRefresh.setRefreshing(true);
            } else if (resource.status == Resource.Status.SUCCESS) {
                binding.swipeRefresh.setRefreshing(false);
                List<Donation> filtered = filterDonations(resource.data);
                adapter.submitList(filtered);
                updateEmptyState(filtered.isEmpty());
            } else if (resource.status == Resource.Status.ERROR) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        resource.message != null ? resource.message : getString(R.string.error_generic));
            }
        });
    }

    private List<Donation> filterDonations(List<Donation> all) {
        List<Donation> filtered = new ArrayList<>();
        if (all == null) {
            return filtered;
        }
        for (Donation d : all) {
            String status = d.getStatus();
            switch (mode) {
                case MODE_ACTIVE:
                    if (!Constants.STATUS_COMPLETED.equals(status)
                            && !Constants.STATUS_EXPIRED.equals(status)
                            && !Constants.STATUS_CANCELLED.equals(status)) {
                        filtered.add(d);
                    }
                    break;
                case MODE_PENDING_REQUESTS:
                    if (d.getPendingRequestCount() > 0
                            || Constants.STATUS_REQUEST_RECEIVED.equals(status)) {
                        filtered.add(d);
                    }
                    break;
                case MODE_ACCEPTED:
                    if (Constants.STATUS_ACCEPTED.equals(status)
                            || Constants.STATUS_FULLY_RESERVED.equals(status)
                            || Constants.STATUS_PICKUP_SCHEDULED.equals(status)
                            || Constants.STATUS_PICKED_UP.equals(status)) {
                        filtered.add(d);
                    }
                    break;
                case MODE_PARTIALLY_ACCEPTED:
                    if (Constants.STATUS_PARTIALLY_RESERVED.equals(status)
                            || (d.getEffectiveReservedQuantity() > 0
                            && d.getEffectiveAvailableQuantity() > 0
                            && !Constants.STATUS_EXPIRED.equals(status)
                            && !Constants.STATUS_CANCELLED.equals(status)
                            && !Constants.STATUS_COMPLETED.equals(status))) {
                        filtered.add(d);
                    }
                    break;
                case MODE_COMPLETED:
                    if (Constants.STATUS_COMPLETED.equals(status)) {
                        filtered.add(d);
                    }
                    break;
                case MODE_EXPIRED:
                    if (Constants.STATUS_EXPIRED.equals(status)) {
                        filtered.add(d);
                    }
                    break;
                case MODE_CANCELLED:
                    if (Constants.STATUS_CANCELLED.equals(status)) {
                        filtered.add(d);
                    }
                    break;
                case MODE_HISTORY:
                default:
                    // Complete donation history (all donations newest first, including completed & expired)
                    filtered.add(d);
                    break;
            }
        }
        return filtered;
    }

    private void updateEmptyState(boolean isEmpty) {
        binding.layoutEmptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        if (isEmpty) {
            int msgRes;
            switch (mode) {
                case MODE_PENDING_REQUESTS:
                    msgRes = R.string.empty_donations_pending;
                    break;
                case MODE_ACCEPTED:
                    msgRes = R.string.empty_donations_accepted;
                    break;
                case MODE_PARTIALLY_ACCEPTED:
                    msgRes = R.string.empty_donations_partial;
                    break;
                case MODE_COMPLETED:
                    msgRes = R.string.empty_donations_completed;
                    break;
                case MODE_EXPIRED:
                    msgRes = R.string.empty_donations_expired;
                    break;
                case MODE_CANCELLED:
                    msgRes = R.string.empty_donations_cancelled;
                    break;
                case MODE_HISTORY:
                    msgRes = R.string.empty_donor_history;
                    break;
                case MODE_ACTIVE:
                default:
                    msgRes = R.string.empty_donations_active;
                    break;
            }
            binding.tvEmptyMessage.setText(msgRes);
        }
    }

    @Override
    public void onItemClick(Donation donation) {
        Intent intent = new Intent(requireContext(), DonorDonationDetailActivity.class);
        intent.putExtra(Constants.EXTRA_DONATION_ID, donation.getId());
        startActivity(intent);
    }

    @Override
    public void onEditClick(Donation donation) {
        Intent intent = new Intent(requireContext(), AddEditDonationActivity.class);
        intent.putExtra(Constants.EXTRA_DONATION_ID, donation.getId());
        startActivity(intent);
    }

    @Override
    public void onDeleteClick(Donation donation) {
        DonorActionHelper.showDeleteConfirmDialog(requireContext(), () -> {
            if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            donorViewModel.deleteDonation(donation.getId()).observe(getViewLifecycleOwner(), res -> {
                if (res.status == Resource.Status.LOADING) {
                    if (!loadingDialog.isShowing() && isAdded()) loadingDialog.show();
                } else {
                    if (loadingDialog.isShowing()) loadingDialog.dismiss();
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

    @Override
    public void onRateNgoClick(Donation donation) {
        // Ratings are handled per completed FoodRequest inside DonorDonationDetailActivity
        onItemClick(donation);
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
