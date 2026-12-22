package com.foodconnect.app.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.foodconnect.app.R;
import com.foodconnect.app.activities.NgoDonationDetailActivity;
import com.foodconnect.app.adapters.FoodRequestAdapter;
import com.foodconnect.app.databinding.FragmentDonationListBinding;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.repositories.ReviewRepository;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.DonorActionHelper;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.RequestActionHelper;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.viewmodels.FoodRequestViewModel;
import com.foodconnect.app.viewmodels.NgoViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Filtered list fragment for NGO/Receiver's Active Food Requests or Request History tabs.
 */
public class NgoPickupListFragment extends Fragment implements FoodRequestAdapter.OnRequestActionListener {

    public static final String MODE_ACTIVE = "ACTIVE";
    public static final String MODE_HISTORY = "HISTORY";
    private static final String ARG_MODE = "arg_ngo_pickup_mode";

    private FragmentDonationListBinding binding;
    private FoodRequestViewModel foodRequestViewModel;
    private NgoViewModel ngoViewModel;
    private ReviewRepository reviewRepository;
    private FoodRequestAdapter adapter;
    private AlertDialog loadingDialog;
    private String mode = MODE_ACTIVE;

    public static NgoPickupListFragment newInstance(String mode) {
        NgoPickupListFragment fragment = new NgoPickupListFragment();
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

        foodRequestViewModel = new ViewModelProvider(requireActivity()).get(FoodRequestViewModel.class);
        ngoViewModel = new ViewModelProvider(requireActivity()).get(NgoViewModel.class);
        reviewRepository = new ReviewRepository();
        loadingDialog = DialogUtil.createLoadingDialog(requireActivity(), getString(R.string.loading_updating_status));

        adapter = new FoodRequestAdapter(false, this);
        binding.recyclerDonations.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerDonations.setAdapter(adapter);

        binding.swipeRefresh.setColorSchemeResources(R.color.md_theme_primary);
        binding.swipeRefresh.setOnRefreshListener(() -> {
            if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            foodRequestViewModel.refreshMySubmittedRequests();
        });

        observeRequests();
    }

    private void observeRequests() {
        foodRequestViewModel.getMySubmittedRequests().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.LOADING) {
                binding.swipeRefresh.setRefreshing(true);
            } else if (resource.status == Resource.Status.SUCCESS) {
                binding.swipeRefresh.setRefreshing(false);
                List<FoodRequest> filtered = filterRequests(resource.data);
                adapter.submitList(filtered);
                binding.layoutEmptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
                if (filtered.isEmpty()) {
                    binding.tvEmptyMessage.setText(MODE_ACTIVE.equals(mode)
                            ? R.string.empty_active_pickups
                            : R.string.empty_pickup_history);
                }
            } else if (resource.status == Resource.Status.ERROR) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        resource.message != null ? resource.message : getString(R.string.error_generic));
            }
        });
    }

    private List<FoodRequest> filterRequests(List<FoodRequest> all) {
        List<FoodRequest> list = new ArrayList<>();
        if (all == null) {
            return list;
        }
        for (FoodRequest r : all) {
            String status = r.getStatus();
            if (MODE_ACTIVE.equals(mode)) {
                if (Constants.REQ_STATUS_PENDING.equals(status)
                        || Constants.REQ_STATUS_ACCEPTED.equals(status)
                        || Constants.REQ_STATUS_PICKUP_SCHEDULED.equals(status)
                        || Constants.REQ_STATUS_PICKED_UP.equals(status)
                        || Constants.REQ_STATUS_HANDED_OVER.equals(status)
                        || Constants.REQ_STATUS_AWAITING_CONFIRMATION.equals(status)) {
                    list.add(r);
                }
            } else {
                if (Constants.REQ_STATUS_COMPLETED.equals(status)
                        || Constants.REQ_STATUS_REJECTED.equals(status)
                        || Constants.REQ_STATUS_CANCELLED.equals(status)
                        || Constants.REQ_STATUS_UNAVAILABLE.equals(status)) {
                    list.add(r);
                }
            }
        }
        return list;
    }

    @Override
    public void onItemClick(FoodRequest request) {
        Intent intent = new Intent(requireContext(), NgoDonationDetailActivity.class);
        intent.putExtra(Constants.EXTRA_DONATION_ID, request.getDonationId());
        double[] coords = ngoViewModel.getUserLocation();
        intent.putExtra(Constants.EXTRA_LATITUDE, coords[0]);
        intent.putExtra(Constants.EXTRA_LONGITUDE, coords[1]);
        startActivity(intent);
    }

    @Override
    public void onAccept(FoodRequest request) {
    }

    @Override
    public void onReject(FoodRequest request) {
    }

    @Override
    public void onSchedulePickup(FoodRequest request) {
        RequestActionHelper.pickPickupSlot(requireActivity(), (ts, formatted) -> observeMutation(
                foodRequestViewModel.schedulePickup(request.getId(), ts, formatted),
                R.string.msg_pickup_scheduled
        ));
    }

    @Override
    public void onMarkPickedUp(FoodRequest request) {
        observeMutation(
                foodRequestViewModel.markRequestPickedUp(request.getId()),
                R.string.msg_marked_picked_up
        );
    }

    @Override
    public void onMarkHandedOver(FoodRequest request) {
    }

    @Override
    public void onConfirmReceived(FoodRequest request) {
        String unit = request.getUnit() != null && !request.getUnit().isEmpty() ? request.getUnit() : "Meals";
        int accepted = request.getEffectiveAcceptedQuantity();
        RequestActionHelper.showConfirmReceiptDialog(requireActivity(), accepted, unit, actualQty -> observeMutation(
                foodRequestViewModel.confirmReceipt(request.getId(), actualQty),
                R.string.msg_receipt_confirmed
        ));
    }

    @Override
    public void onMarkCompleted(FoodRequest request) {
        onConfirmReceived(request);
    }

    @Override
    public void onCancel(FoodRequest request) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_cancel_pickup_title)
                .setMessage(R.string.dialog_cancel_pickup_body)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> observeMutation(
                        foodRequestViewModel.cancelFoodRequest(request.getId()),
                        R.string.msg_request_cancelled
                ))
                .show();
    }

    @Override
    public void onRateCounterpart(FoodRequest request) {
        DonorActionHelper.showRateUserDialog(requireContext(), R.string.btn_rate_donor, (rating, comment) ->
                observeMutation(
                        reviewRepository.submitReview(request.getId(), rating, comment),
                        R.string.msg_donor_rated
                ));
    }

    private void observeMutation(LiveData<Resource<String>> liveData, int successMsgRes) {
        if (!NetworkUtil.isNetworkAvailable(requireContext())) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }
        liveData.observe(getViewLifecycleOwner(), res -> {
            if (res.status == Resource.Status.LOADING) {
                if (loadingDialog != null && !loadingDialog.isShowing() && isAdded()) {
                    loadingDialog.show();
                }
            } else {
                if (loadingDialog != null && loadingDialog.isShowing()) {
                    loadingDialog.dismiss();
                }
                if (res.status == Resource.Status.SUCCESS) {
                    Toast.makeText(requireContext(), successMsgRes, Toast.LENGTH_SHORT).show();
                } else if (res.status == Resource.Status.ERROR) {
                    DialogUtil.showErrorSnackbar(binding.getRoot(),
                            res.message != null ? res.message : getString(R.string.error_generic));
                }
            }
        });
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
