package com.foodconnect.app.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.FragmentAdminDemoDataBinding;
import com.foodconnect.app.demo.DemoDataRepository;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.Resource;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Admin-only Demo Data Management Console (Part 17):
 * Generate Users, Insert Base Dataset, Generate Additional Batch, Check Stats & Summary,
 * Validate Relationships & Integrity, and Safe Reset (deletes ONLY `isDemo == true` docs).
 */
public class AdminDemoDataFragment extends Fragment {

    private FragmentAdminDemoDataBinding binding;
    private DemoDataRepository demoRepository;
    private boolean isBusy = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAdminDemoDataBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        demoRepository = new DemoDataRepository();

        DialogUtil.setSafeOnClickListener(binding.btnDemoGenerateUsers, v -> runAction(() ->
                demoRepository.seedDemoUsersOnly().observe(getViewLifecycleOwner(), this::handleResult)));

        DialogUtil.setSafeOnClickListener(binding.btnDemoInsertAll, v -> runAction(() ->
                demoRepository.insertBaseDemoDataset().observe(getViewLifecycleOwner(), this::handleResult)));

        DialogUtil.setSafeOnClickListener(binding.btnDemoGenerateMore, v -> runAction(() ->
                demoRepository.generateAdditionalDemoBatch().observe(getViewLifecycleOwner(), this::handleResult)));

        DialogUtil.setSafeOnClickListener(binding.btnDemoCheckStats, v -> runAction(() ->
                demoRepository.inspectDemoAndCollectionStats().observe(getViewLifecycleOwner(), this::handleResult)));

        DialogUtil.setSafeOnClickListener(binding.btnDemoValidateIntegrity, v -> runAction(() ->
                demoRepository.validateLiveDemoIntegrity().observe(getViewLifecycleOwner(), this::handleResult)));

        DialogUtil.setSafeOnClickListener(binding.btnDemoResetAll, v ->
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.dialog_demo_reset_title)
                        .setMessage(R.string.dialog_demo_reset_body)
                        .setNegativeButton(R.string.action_cancel, null)
                        .setPositiveButton(R.string.btn_confirm_reset_demo, (d, w) -> runAction(() ->
                                demoRepository.resetDemoDataOnly().observe(getViewLifecycleOwner(), this::handleResult)))
                        .show());
    }

    private void runAction(Runnable task) {
        if (isBusy) return;
        if (!NetworkUtil.isNetworkAvailable(requireContext())) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }
        task.run();
    }

    private void handleResult(Resource<DemoDataRepository.OperationReport> res) {
        if (res.status == Resource.Status.LOADING) {
            setBusy(true);
            return;
        }
        setBusy(false);
        if (res.status == Resource.Status.SUCCESS && res.data != null) {
            renderReport(res.data);
            DialogUtil.showSuccessSnackbar(binding.getRoot(), res.data.title);
        } else if (res.status == Resource.Status.ERROR) {
            DialogUtil.showErrorSnackbar(binding.getRoot(),
                    res.message != null ? res.message : getString(R.string.error_generic));
        }
    }

    private void setBusy(boolean busy) {
        isBusy = busy;
        if (binding == null) return;
        binding.progressDemo.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.btnDemoGenerateUsers.setEnabled(!busy);
        binding.btnDemoInsertAll.setEnabled(!busy);
        binding.btnDemoGenerateMore.setEnabled(!busy);
        binding.btnDemoCheckStats.setEnabled(!busy);
        binding.btnDemoValidateIntegrity.setEnabled(!busy);
        binding.btnDemoResetAll.setEnabled(!busy);
    }

    private void renderReport(DemoDataRepository.OperationReport report) {
        if (binding == null) return;
        binding.tvReportTitle.setText(report.title);

        StringBuilder sb = new StringBuilder();
        sb.append("Batch ID: ").append(report.batchId).append("\n");
        sb.append("• Demo Users: ").append(report.usersCount)
                .append(" (Business Profiles: ").append(report.businessProfilesCount).append(")\n");
        sb.append("• Donations: ").append(report.donationsCount).append("\n");
        sb.append("• Food Requests: ").append(report.requestsCount).append("\n");
        sb.append("• Notifications: ").append(report.notificationsCount).append("\n");
        sb.append("• Reviews: ").append(report.reviewsCount).append("\n");
        sb.append("• Verification Records: ").append(report.verificationsCount).append("\n");
        sb.append("• Reports: ").append(report.reportsCount)
                .append(" | Broadcasts: ").append(report.broadcastsCount).append("\n");
        sb.append("• Failed Operations: ").append(report.failedWrites).append("\n");
        sb.append("• Invalid Relationships: ")
                .append(report.validationErrors != null ? report.validationErrors.size() : 0);

        if (report.realRecordsPreserved > 0) {
            sb.append("\n• Real Non-Demo Docs Preserved: ").append(report.realRecordsPreserved);
        }
        if (report.extraNotes != null && !report.extraNotes.isEmpty()) {
            sb.append("\n\n").append(report.extraNotes);
        }
        if (report.validationErrors != null && !report.validationErrors.isEmpty()) {
            sb.append("\n\nValidation Issues (first 10):");
            int max = Math.min(10, report.validationErrors.size());
            for (int i = 0; i < max; i++) {
                sb.append("\n- ").append(report.validationErrors.get(i));
            }
        }
        binding.tvReportBody.setText(sb.toString());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
