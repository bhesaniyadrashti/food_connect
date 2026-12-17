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

import com.foodconnect.app.R;
import com.foodconnect.app.adapters.AdminReportAdapter;
import com.foodconnect.app.databinding.FragmentAdminReportsBinding;
import com.foodconnect.app.models.Report;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.viewmodels.AdminViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Collections;
import java.util.List;

/**
 * Admin screen to review and resolve reports/complaints submitted by users.
 */
public class AdminReportsFragment extends Fragment implements AdminReportAdapter.OnReportActionListener {

    private FragmentAdminReportsBinding binding;
    private AdminViewModel adminViewModel;
    private AdminReportAdapter adapter;
    private AlertDialog loadingDialog;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAdminReportsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        adminViewModel = new ViewModelProvider(requireActivity()).get(AdminViewModel.class);
        loadingDialog = DialogUtil.createLoadingDialog(requireActivity(), getString(R.string.loading_please_wait));

        adapter = new AdminReportAdapter(this);
        binding.recyclerReports.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerReports.setAdapter(adapter);

        binding.swipeRefresh.setColorSchemeResources(R.color.md_theme_primary);
        binding.swipeRefresh.setOnRefreshListener(() -> {
            if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            adminViewModel.refreshReports();
        });

        adminViewModel.getUserMap().observe(getViewLifecycleOwner(), map -> adapter.setUserMap(map));
        adminViewModel.getAllReports().observe(getViewLifecycleOwner(), res -> {
            if (res.status == Resource.Status.LOADING) {
                binding.swipeRefresh.setRefreshing(true);
            } else if (res.status == Resource.Status.SUCCESS) {
                binding.swipeRefresh.setRefreshing(false);
                List<Report> list = res.data != null ? res.data : Collections.emptyList();
                adapter.submitList(list);
                binding.layoutEmptyState.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            } else if (res.status == Resource.Status.ERROR) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        res.message != null ? res.message : getString(R.string.error_generic));
            }
        });
    }

    @Override
    public void onResolveReport(Report report) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_resolve_report_title)
                .setMessage(R.string.dialog_resolve_report_body)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.btn_resolve_report, (d, w) -> {
                    if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                        return;
                    }
                    adminViewModel.deleteReport(report.getId()).observe(getViewLifecycleOwner(), res -> {
                        if (res.status == Resource.Status.LOADING) {
                            if (loadingDialog != null && !loadingDialog.isShowing() && isAdded()) {
                                loadingDialog.show();
                            }
                        } else {
                            if (loadingDialog != null && loadingDialog.isShowing()) {
                                loadingDialog.dismiss();
                            }
                            if (res.status == Resource.Status.SUCCESS) {
                                DialogUtil.showSuccessSnackbar(
                                        binding.getRoot(), getString(R.string.msg_report_resolved));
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
    public void onDestroyView() {
        super.onDestroyView();
        if (loadingDialog != null && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
        binding = null;
    }
}
