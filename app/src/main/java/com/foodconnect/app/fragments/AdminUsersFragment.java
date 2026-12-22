package com.foodconnect.app.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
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
import com.foodconnect.app.activities.UserProfileActivity;
import com.foodconnect.app.adapters.AdminUserAdapter;
import com.foodconnect.app.databinding.FragmentAdminUsersBinding;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.viewmodels.AdminViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Admin screen to search, filter, block/unblock, and delete users.
 */
public class AdminUsersFragment extends Fragment implements AdminUserAdapter.OnUserActionListener {

    public static final int FILTER_ALL = 0;
    public static final int FILTER_DONORS = 1;
    public static final int FILTER_NGOS = 2;
    public static final int FILTER_RECEIVERS = 3;
    public static final int FILTER_BLOCKED = 4;
    public static final int FILTER_RECEIVERS_HELPED = 5;

    private FragmentAdminUsersBinding binding;
    private AdminViewModel adminViewModel;
    private AdminUserAdapter adapter;
    private AlertDialog loadingDialog;

    private int activeFilter = FILTER_ALL;
    private String searchQuery = "";
    private List<User> allUsers = Collections.emptyList();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAdminUsersBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        adminViewModel = new ViewModelProvider(requireActivity()).get(AdminViewModel.class);
        loadingDialog = DialogUtil.createLoadingDialog(requireActivity(), getString(R.string.loading_please_wait));

        FirebaseUser currentAdmin = FirebaseAuth.getInstance().getCurrentUser();
        String adminUid = currentAdmin != null ? currentAdmin.getUid() : "";

        adapter = new AdminUserAdapter(adminUid, this);
        binding.recyclerUsers.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerUsers.setAdapter(adapter);

        binding.swipeRefresh.setColorSchemeResources(R.color.md_theme_primary);
        binding.swipeRefresh.setOnRefreshListener(() -> {
            if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            adminViewModel.refreshUsers();
        });

        binding.etSearchUsers.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s == null ? "" : s.toString().trim().toLowerCase(Locale.getDefault());
                applyFilter();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        Integer requestedFilter = adminViewModel.consumeRequestedUserFilter();
        if (requestedFilter != null) {
            activeFilter = requestedFilter;
            if (activeFilter == FILTER_RECEIVERS) {
                binding.chipFilterReceivers.setChecked(true);
            } else if (activeFilter == FILTER_RECEIVERS_HELPED) {
                binding.chipFilterReceiversHelped.setChecked(true);
            }
        }

        binding.chipGroupUserFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipFilterDonors)) {
                activeFilter = FILTER_DONORS;
            } else if (checkedIds.contains(R.id.chipFilterNgos)) {
                activeFilter = FILTER_NGOS;
            } else if (checkedIds.contains(R.id.chipFilterReceivers)) {
                activeFilter = FILTER_RECEIVERS;
            } else if (checkedIds.contains(R.id.chipFilterReceiversHelped)) {
                activeFilter = FILTER_RECEIVERS_HELPED;
            } else if (checkedIds.contains(R.id.chipFilterBlocked)) {
                activeFilter = FILTER_BLOCKED;
            } else {
                activeFilter = FILTER_ALL;
            }
            applyFilter();
        });

        adminViewModel.getAllFoodRequests().observe(getViewLifecycleOwner(), res -> {
            if (activeFilter == FILTER_RECEIVERS_HELPED) {
                applyFilter();
            }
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
        java.util.Set<String> helpedReceiverUids = adminViewModel.getReceiversHelpedUids();
        List<User> filtered = new ArrayList<>();
        for (User u : allUsers) {
            if (activeFilter == FILTER_DONORS && !Constants.ROLE_DONOR.equals(u.getRole())) {
                continue;
            }
            if (activeFilter == FILTER_NGOS && !Constants.ROLE_NGO.equals(u.getRole())) {
                continue;
            }
            if (activeFilter == FILTER_RECEIVERS && !Constants.ROLE_RECEIVER.equals(u.getRole())) {
                continue;
            }
            if (activeFilter == FILTER_RECEIVERS_HELPED
                    && (!Constants.ROLE_RECEIVER.equals(u.getRole())
                    || !helpedReceiverUids.contains(u.getUid()))) {
                continue;
            }
            if (activeFilter == FILTER_BLOCKED && !u.isBlocked()) {
                continue;
            }
            if (!searchQuery.isEmpty()) {
                String name = u.getName() != null ? u.getName().toLowerCase(Locale.getDefault()) : "";
                String email = u.getEmail() != null ? u.getEmail().toLowerCase(Locale.getDefault()) : "";
                String phone = u.getPhone() != null ? u.getPhone().toLowerCase(Locale.getDefault()) : "";
                if (!name.contains(searchQuery) && !email.contains(searchQuery) && !phone.contains(searchQuery)) {
                    continue;
                }
            }
            filtered.add(u);
        }
        adapter.submitList(filtered);
        binding.layoutEmptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onToggleBlock(User user) {
        boolean willBlock = !user.isBlocked();
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(willBlock ? R.string.dialog_block_user_title : R.string.dialog_unblock_user_title)
                .setMessage(getString(
                        willBlock ? R.string.dialog_block_user_body : R.string.dialog_unblock_user_body,
                        user.getName()
                ))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(willBlock ? R.string.btn_block : R.string.btn_unblock, (d, w) -> {
                    if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                        return;
                    }
                    adminViewModel.setUserBlocked(user.getUid(), willBlock).observe(getViewLifecycleOwner(), res -> {
                        if (res.status == Resource.Status.LOADING) {
                            showLoading(true);
                        } else {
                            showLoading(false);
                            if (res.status == Resource.Status.SUCCESS) {
                                DialogUtil.showSuccessSnackbar(binding.getRoot(), getString(
                                        willBlock ? R.string.msg_user_blocked : R.string.msg_user_unblocked));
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
    public void onDeleteUser(User user) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_delete_user_title)
                .setMessage(getString(R.string.dialog_delete_user_body, user.getName()))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.btn_delete, (d, w) -> {
                    if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                        return;
                    }
                    adminViewModel.deleteUser(user.getUid()).observe(getViewLifecycleOwner(), res -> {
                        if (res.status == Resource.Status.LOADING) {
                            showLoading(true);
                        } else {
                            showLoading(false);
                            if (res.status == Resource.Status.SUCCESS) {
                                DialogUtil.showSuccessSnackbar(binding.getRoot(), getString(R.string.msg_user_deleted));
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
    public void onToggleFeatured(User user) {
        if (!NetworkUtil.isNetworkAvailable(requireContext())) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }
        boolean nextFeatured = !user.isFeatured();
        adminViewModel.setDonorFeatured(user.getUid(), nextFeatured).observe(getViewLifecycleOwner(), res -> {
            if (res.status == Resource.Status.LOADING) {
                showLoading(true);
            } else {
                showLoading(false);
                if (res.status == Resource.Status.SUCCESS) {
                    DialogUtil.showSuccessSnackbar(binding.getRoot(), getString(
                            nextFeatured ? R.string.msg_donor_featured : R.string.msg_donor_unfeatured));
                } else if (res.status == Resource.Status.ERROR) {
                    DialogUtil.showErrorSnackbar(binding.getRoot(),
                            res.message != null ? res.message : getString(R.string.error_generic));
                }
            }
        });
    }

    @Override
    public void onViewProfile(User user) {
        if (user != null && user.getUid() != null) {
            Intent intent = new Intent(requireContext(), UserProfileActivity.class);
            intent.putExtra(Constants.EXTRA_USER_ID, user.getUid());
            startActivity(intent);
        }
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
