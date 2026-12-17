package com.foodconnect.app.fragments;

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

import com.bumptech.glide.Glide;
import com.foodconnect.app.R;
import com.foodconnect.app.adapters.AdminNgoAdapter;
import com.foodconnect.app.databinding.DialogCertificatePreviewBinding;
import com.foodconnect.app.databinding.DialogRejectNgoBinding;
import com.foodconnect.app.databinding.FragmentAdminNgoApprovalsBinding;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.utils.Validator;
import com.foodconnect.app.viewmodels.AdminViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Admin screen to inspect NGO registration certificates and approve or reject NGO accounts.
 */
public class AdminNgoApprovalsFragment extends Fragment implements AdminNgoAdapter.OnNgoActionListener {

    private static final int TAB_PENDING = 0;
    private static final int TAB_APPROVED = 1;
    private static final int TAB_REJECTED = 2;

    private FragmentAdminNgoApprovalsBinding binding;
    private AdminViewModel adminViewModel;
    private AdminNgoAdapter adapter;
    private AlertDialog loadingDialog;

    private int currentTab = TAB_PENDING;
    private List<User> allUsers = Collections.emptyList();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAdminNgoApprovalsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        adminViewModel = new ViewModelProvider(requireActivity()).get(AdminViewModel.class);
        loadingDialog = DialogUtil.createLoadingDialog(requireActivity(), getString(R.string.loading_please_wait));

        adapter = new AdminNgoAdapter(this);
        binding.recyclerNgos.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerNgos.setAdapter(adapter);

        binding.swipeRefresh.setColorSchemeResources(R.color.md_theme_primary);
        binding.swipeRefresh.setOnRefreshListener(() -> {
            if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            adminViewModel.refreshUsers();
        });

        binding.chipGroupNgoStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipNgoApproved)) {
                currentTab = TAB_APPROVED;
            } else if (checkedIds.contains(R.id.chipNgoRejected)) {
                currentTab = TAB_REJECTED;
            } else {
                currentTab = TAB_PENDING;
            }
            applyFilter();
        });

        adminViewModel.getAllUsers().observe(getViewLifecycleOwner(), res -> {
            if (res.status == Resource.Status.LOADING) {
                binding.swipeRefresh.setRefreshing(true);
            } else if (res.status == Resource.Status.SUCCESS) {
                binding.swipeRefresh.setRefreshing(false);
                allUsers = res.data != null ? res.data : Collections.emptyList();
                applyFilter();
            } else if (res.status == Resource.Status.ERROR) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        res.message != null ? res.message : getString(R.string.error_generic));
            }
        });
    }

    private void applyFilter() {
        List<User> filtered = new ArrayList<>();
        for (User u : allUsers) {
            if (!Constants.ROLE_NGO.equals(u.getRole())) {
                continue;
            }
            if (currentTab == TAB_APPROVED && u.isApproved()) {
                filtered.add(u);
            } else if (currentTab == TAB_REJECTED && !u.isApproved() && u.isNgoRejected()) {
                filtered.add(u);
            } else if (currentTab == TAB_PENDING && !u.isApproved() && !u.isNgoRejected()) {
                filtered.add(u);
            }
        }
        adapter.submitList(filtered);
        binding.layoutEmptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onViewCertificate(User ngo) {
        DialogCertificatePreviewBinding previewBinding =
                DialogCertificatePreviewBinding.inflate(getLayoutInflater());
        String certUrl = ngo.getCertificateUrl();
        Glide.with(this)
                .load(certUrl != null && !certUrl.isEmpty() ? certUrl : null)
                .placeholder(R.drawable.ic_empty_box)
                .fallback(R.drawable.ic_empty_box)
                .error(R.drawable.ic_empty_box)
                .into(previewBinding.ivCertificateFull);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.title_certificate_preview) + " - " + ngo.getName())
                .setView(previewBinding.getRoot())
                .setPositiveButton(R.string.action_confirm, null)
                .show();
    }

    @Override
    public void onApprove(User ngo) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_approve_ngo_title)
                .setMessage(getString(R.string.dialog_approve_ngo_body, ngo.getName()))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.btn_approve, (d, w) -> performApprove(ngo.getUid()))
                .show();
    }

    private void performApprove(String ngoUid) {
        if (!NetworkUtil.isNetworkAvailable(requireContext())) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }
        adminViewModel.approveNgo(ngoUid).observe(getViewLifecycleOwner(), res -> {
            if (res.status == Resource.Status.LOADING) {
                showLoading(true);
            } else {
                showLoading(false);
                if (res.status == Resource.Status.SUCCESS) {
                    DialogUtil.showSuccessSnackbar(binding.getRoot(), getString(R.string.msg_ngo_approved));
                } else if (res.status == Resource.Status.ERROR) {
                    DialogUtil.showErrorSnackbar(binding.getRoot(),
                            res.message != null ? res.message : getString(R.string.error_generic));
                }
            }
        });
    }

    @Override
    public void onReject(User ngo) {
        DialogRejectNgoBinding rejectBinding = DialogRejectNgoBinding.inflate(getLayoutInflater());
        DialogUtil.clearErrorOnType(rejectBinding.tilRejectionReason, rejectBinding.etRejectionReason);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_reject_ngo_title)
                .setView(rejectBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.btn_reject, null)
                .create();

        dialog.setOnShowListener(d ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                    String reason = rejectBinding.etRejectionReason.getText() == null
                            ? "" : rejectBinding.etRejectionReason.getText().toString().trim();
                    String err = Validator.validateNonEmptyText(
                            requireContext(), reason, R.string.error_rejection_reason_required);
                    rejectBinding.tilRejectionReason.setError(err);
                    if (err != null) {
                        return;
                    }
                    if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                        return;
                    }
                    dialog.dismiss();
                    performReject(ngo.getUid(), reason);
                })
        );
        dialog.show();
    }

    private void performReject(String ngoUid, String reason) {
        adminViewModel.rejectNgo(ngoUid, reason).observe(getViewLifecycleOwner(), res -> {
            if (res.status == Resource.Status.LOADING) {
                showLoading(true);
            } else {
                showLoading(false);
                if (res.status == Resource.Status.SUCCESS) {
                    DialogUtil.showSuccessSnackbar(binding.getRoot(), getString(R.string.msg_ngo_rejected));
                } else if (res.status == Resource.Status.ERROR) {
                    DialogUtil.showErrorSnackbar(binding.getRoot(),
                            res.message != null ? res.message : getString(R.string.error_generic));
                }
            }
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
