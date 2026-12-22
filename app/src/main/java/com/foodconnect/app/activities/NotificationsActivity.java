package com.foodconnect.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.foodconnect.app.R;
import com.foodconnect.app.adapters.NotificationAdapter;
import com.foodconnect.app.databinding.ActivityNotificationsBinding;
import com.foodconnect.app.models.AppNotification;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.ExpiryClassifier;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.NotificationHelper;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.viewmodels.NotificationViewModel;

import java.util.Collections;
import java.util.List;

/**
 * Displays all received notifications for the signed-in user with mark-as-read and deep linking.
 */
public class NotificationsActivity extends AppCompatActivity {

    private ActivityNotificationsBinding binding;
    private NotificationViewModel viewModel;
    private NotificationAdapter adapter;
    private String selectedCategory = ExpiryClassifier.NOTIF_CAT_ALL;
    private List<AppNotification> allNotifications = Collections.emptyList();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityNotificationsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(NotificationViewModel.class);
        binding.toolbar.setNavigationOnClickListener(v -> finish());

        adapter = new NotificationAdapter(this::handleNotificationClick);
        binding.recyclerNotifications.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerNotifications.setAdapter(adapter);

        binding.swipeRefresh.setColorSchemeResources(R.color.md_theme_primary);
        binding.swipeRefresh.setOnRefreshListener(() -> {
            if (!NetworkUtil.isNetworkAvailable(this)) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            viewModel.refresh();
        });

        DialogUtil.setSafeOnClickListener(binding.btnMarkAllRead, v ->
                viewModel.markAllAsRead(allNotifications));

        binding.chipGroupNotifCategory.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipNotifUrgent)) {
                selectedCategory = ExpiryClassifier.NOTIF_CAT_URGENT;
            } else if (checkedIds.contains(R.id.chipNotifExpiringSoon)) {
                selectedCategory = ExpiryClassifier.NOTIF_CAT_EXPIRING_SOON;
            } else if (checkedIds.contains(R.id.chipNotifRequests)) {
                selectedCategory = ExpiryClassifier.NOTIF_CAT_REQUESTS;
            } else if (checkedIds.contains(R.id.chipNotifAcceptedRejected)) {
                selectedCategory = ExpiryClassifier.NOTIF_CAT_ACCEPTED_REJECTED;
            } else if (checkedIds.contains(R.id.chipNotifPickupUpdates)) {
                selectedCategory = ExpiryClassifier.NOTIF_CAT_PICKUP_UPDATES;
            } else if (checkedIds.contains(R.id.chipNotifCompleted)) {
                selectedCategory = ExpiryClassifier.NOTIF_CAT_COMPLETED;
            } else if (checkedIds.contains(R.id.chipNotifSystemAdmin)) {
                selectedCategory = ExpiryClassifier.NOTIF_CAT_SYSTEM_ADMIN;
            } else {
                selectedCategory = ExpiryClassifier.NOTIF_CAT_ALL;
            }
            applyCategoryFilter();
        });

        observeNotifications();
    }

    private void observeNotifications() {
        viewModel.getNotifications().observe(this, res -> {
            if (res.status == Resource.Status.LOADING) {
                binding.swipeRefresh.setRefreshing(true);
            } else if (res.status == Resource.Status.SUCCESS) {
                binding.swipeRefresh.setRefreshing(false);
                allNotifications = res.data != null ? res.data : Collections.emptyList();
                applyCategoryFilter();

                boolean hasUnread = false;
                for (AppNotification n : allNotifications) {
                    if (!n.isRead()) {
                        hasUnread = true;
                        break;
                    }
                }
                binding.btnMarkAllRead.setVisibility(hasUnread ? View.VISIBLE : View.GONE);
            } else if (res.status == Resource.Status.ERROR) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        res.message != null ? res.message : getString(R.string.error_generic));
            }
        });
    }

    private void applyCategoryFilter() {
        List<AppNotification> filtered = ExpiryClassifier.filterNotificationsByCategory(
                allNotifications, selectedCategory);
        adapter.submitList(filtered);
        binding.layoutEmptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void handleNotificationClick(AppNotification notification) {
        if (!notification.isRead() && notification.getId() != null) {
            viewModel.markAsRead(notification.getId());
        }
        Intent target = NotificationHelper.buildDeepLinkIntent(
                this, notification.getType(), notification.getDonationId());
        if (!(target.getComponent() != null
                && NotificationsActivity.class.getName().equals(target.getComponent().getClassName()))) {
            startActivity(target);
        }
    }
}
