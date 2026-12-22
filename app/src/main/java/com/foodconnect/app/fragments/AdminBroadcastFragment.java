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

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.FragmentAdminBroadcastBinding;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.utils.Validator;
import com.foodconnect.app.viewmodels.AdminViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Admin screen to compose and send broadcast notifications to All users, only Donors, or only NGOs.
 */
public class AdminBroadcastFragment extends Fragment {

    private FragmentAdminBroadcastBinding binding;
    private AdminViewModel adminViewModel;
    private AlertDialog loadingDialog;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAdminBroadcastBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        adminViewModel = new ViewModelProvider(requireActivity()).get(AdminViewModel.class);
        loadingDialog = DialogUtil.createLoadingDialog(
                requireActivity(), getString(R.string.loading_sending_broadcast));

        DialogUtil.clearErrorOnType(binding.tilBroadcastTitle, binding.etBroadcastTitle);
        DialogUtil.clearErrorOnType(binding.tilBroadcastMessage, binding.etBroadcastMessage);

        DialogUtil.setSafeOnClickListener(binding.btnSendBroadcast, v -> validateAndConfirm());
    }

    private void validateAndConfirm() {
        String title = binding.etBroadcastTitle.getText() == null
                ? "" : binding.etBroadcastTitle.getText().toString().trim();
        String message = binding.etBroadcastMessage.getText() == null
                ? "" : binding.etBroadcastMessage.getText().toString().trim();

        String titleErr = Validator.validateNonEmptyText(
                requireContext(), title, R.string.error_broadcast_title_required);
        String msgErr = Validator.validateNonEmptyText(
                requireContext(), message, R.string.error_broadcast_message_required);

        binding.tilBroadcastTitle.setError(titleErr);
        binding.tilBroadcastMessage.setError(msgErr);

        if (titleErr != null || msgErr != null) {
            return;
        }

        if (!NetworkUtil.isNetworkAvailable(requireContext())) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }

        String targetGroup = Constants.BROADCAST_TARGET_ALL;
        String targetLabel = getString(R.string.target_all_users);
        int checkedId = binding.chipGroupTarget.getCheckedChipId();
        if (checkedId == R.id.chipTargetDonors) {
            targetGroup = Constants.BROADCAST_TARGET_DONOR;
            targetLabel = getString(R.string.target_donors_only);
        } else if (checkedId == R.id.chipTargetNgos) {
            targetGroup = Constants.BROADCAST_TARGET_NGO;
            targetLabel = getString(R.string.target_ngos_only);
        } else if (checkedId == R.id.chipTargetReceivers) {
            targetGroup = Constants.BROADCAST_TARGET_RECEIVER;
            targetLabel = getString(R.string.target_receivers_only);
        }

        final String finalTargetGroup = targetGroup;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_confirm_broadcast_title)
                .setMessage(getString(R.string.dialog_confirm_broadcast_body, targetLabel))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.btn_send_broadcast_now, (d, w) ->
                        dispatchBroadcast(title, message, finalTargetGroup))
                .show();
    }

    private void dispatchBroadcast(String title, String message, String targetGroup) {
        if (!NetworkUtil.isNetworkAvailable(requireContext())) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }

        adminViewModel.sendBroadcast(title, message, targetGroup).observe(getViewLifecycleOwner(), res -> {
            if (res.status == Resource.Status.LOADING) {
                if (loadingDialog != null && !loadingDialog.isShowing() && isAdded()) {
                    loadingDialog.show();
                }
            } else {
                if (loadingDialog != null && loadingDialog.isShowing()) {
                    loadingDialog.dismiss();
                }
                if (res.status == Resource.Status.SUCCESS && res.data != null) {
                    binding.etBroadcastTitle.setText("");
                    binding.etBroadcastMessage.setText("");
                    binding.tilBroadcastTitle.setError(null);
                    binding.tilBroadcastMessage.setError(null);
                    String statusMsg = getString(
                            R.string.msg_broadcast_saved_format,
                            res.data.getRecipientCount()
                    );
                    DialogUtil.showSuccessSnackbar(binding.getRoot(), statusMsg);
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
