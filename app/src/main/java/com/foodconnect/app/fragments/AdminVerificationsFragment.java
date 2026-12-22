package com.foodconnect.app.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.foodconnect.app.R;
import com.foodconnect.app.adapters.AdminVerificationAdapter;
import com.foodconnect.app.databinding.FragmentAdminVerificationsBinding;
import com.foodconnect.app.models.VerificationRequest;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.viewmodels.AdminViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Admin fragment for reviewing and approving/rejecting Business Donor, Individual Donor,
 * and NGO verification badge requests.
 */
public class AdminVerificationsFragment extends Fragment
        implements AdminVerificationAdapter.OnVerificationActionListener {

    private FragmentAdminVerificationsBinding binding;
    private AdminViewModel adminViewModel;
    private AdminVerificationAdapter adapter;
    private AlertDialog loadingDialog;

    private List<VerificationRequest> allRequests = Collections.emptyList();
    private String selectedStatus = Constants.VERIFICATION_PENDING;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAdminVerificationsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        adminViewModel = new ViewModelProvider(requireActivity()).get(AdminViewModel.class);
        loadingDialog = DialogUtil.createLoadingDialog(requireActivity(), getString(R.string.loading_please_wait));

        adapter = new AdminVerificationAdapter(this);
        binding.rvVerifications.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvVerifications.setAdapter(adapter);

        binding.swipeRefresh.setColorSchemeResources(R.color.md_theme_primary);
        binding.swipeRefresh.setOnRefreshListener(() -> {
            if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            adminViewModel.refreshVerificationRequests();
        });

        binding.chipGroupVerifFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipVerifApproved)) {
                selectedStatus = Constants.VERIFICATION_APPROVED;
            } else if (checkedIds.contains(R.id.chipVerifRejected)) {
                selectedStatus = Constants.VERIFICATION_REJECTED;
            } else {
                selectedStatus = Constants.VERIFICATION_PENDING;
            }
            applyFilter();
        });

        adminViewModel.getVerificationRequests().observe(getViewLifecycleOwner(), res -> {
            if (res.status == Resource.Status.LOADING) {
                binding.swipeRefresh.setRefreshing(true);
            } else if (res.status == Resource.Status.SUCCESS) {
                binding.swipeRefresh.setRefreshing(false);
                allRequests = res.data != null ? res.data : Collections.emptyList();
                applyFilter();
            } else if (res.status == Resource.Status.ERROR) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        res.message != null ? res.message : getString(R.string.error_generic));
            }
        });
    }

    private void applyFilter() {
        List<VerificationRequest> filtered = new ArrayList<>();
        for (VerificationRequest vr : allRequests) {
            if (selectedStatus.equals(vr.getStatus())) {
                filtered.add(vr);
            }
        }
        adapter.setItems(filtered);
        binding.tvEmptyVerifications.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onApprove(VerificationRequest request) {
        if (!NetworkUtil.isNetworkAvailable(requireContext())) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }
        adminViewModel.approveVerificationRequest(request).observe(getViewLifecycleOwner(), res -> {
            if (res.status == Resource.Status.LOADING) {
                showLoading(true);
            } else {
                showLoading(false);
                if (res.status == Resource.Status.SUCCESS) {
                    DialogUtil.showSuccessSnackbar(binding.getRoot(), getString(R.string.msg_verification_approved));
                } else if (res.status == Resource.Status.ERROR) {
                    DialogUtil.showErrorSnackbar(binding.getRoot(),
                            res.message != null ? res.message : getString(R.string.error_generic));
                }
            }
        });
    }

    @Override
    public void onReject(VerificationRequest request) {
        EditText input = new EditText(requireContext());
        input.setHint(R.string.hint_verification_reject_reason);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_md);
        input.setPadding(pad, pad, pad, pad);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_reject_verification_title)
                .setView(input)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.btn_reject_badge, (d, w) -> {
                    String reason = input.getText() != null ? input.getText().toString().trim() : "";
                    if (reason.isEmpty()) {
                        reason = "Verification details could not be validated.";
                    }
                    if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                        return;
                    }
                    adminViewModel.rejectVerificationRequest(request, reason).observe(getViewLifecycleOwner(), res -> {
                        if (res.status == Resource.Status.LOADING) {
                            showLoading(true);
                        } else {
                            showLoading(false);
                            if (res.status == Resource.Status.SUCCESS) {
                                DialogUtil.showSuccessSnackbar(binding.getRoot(), getString(R.string.msg_verification_rejected));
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
