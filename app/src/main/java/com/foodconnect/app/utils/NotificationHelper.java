package com.foodconnect.app.utils;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.TaskStackBuilder;
import androidx.lifecycle.ViewModelProvider;

import com.foodconnect.app.R;
import com.foodconnect.app.activities.AdminDashboardActivity;
import com.foodconnect.app.activities.DonorDashboardActivity;
import com.foodconnect.app.activities.DonorDonationDetailActivity;
import com.foodconnect.app.activities.FeaturedDonorsActivity;
import com.foodconnect.app.activities.NgoDashboardActivity;
import com.foodconnect.app.activities.NgoDonationDetailActivity;
import com.foodconnect.app.activities.NotificationsActivity;
import com.foodconnect.app.activities.SplashActivity;
import com.foodconnect.app.viewmodels.NotificationViewModel;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.badge.BadgeUtils;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessaging;

/**
 * Helper for creating FCM notification channels, requesting Android 13+ notification permissions,
 * syncing FCM tokens, and resolving deep-link intents from notification payloads.
 */
public final class NotificationHelper {

    private NotificationHelper() {
    }

    public static void ensureNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager == null) {
                return;
            }
            if (manager.getNotificationChannel(Constants.CHANNEL_ID_GENERAL) == null) {
                NotificationChannel channel = new NotificationChannel(
                        Constants.CHANNEL_ID_GENERAL,
                        context.getString(R.string.notification_channel_name),
                        NotificationManager.IMPORTANCE_HIGH
                );
                channel.setDescription(context.getString(R.string.notification_channel_desc));
                manager.createNotificationChannel(channel);
            }
        }
    }

    public static void requestPermissionIfNeeded(Activity activity,
                                                 ActivityResultLauncher<String> launcher) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !PermissionUtil.hasNotificationPermission(activity)) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    public static void handleNotificationPermissionResult(Activity activity, View rootView, boolean granted) {
        if (Boolean.TRUE.equals(granted) || rootView == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !PermissionUtil.shouldShowNotificationRationale(activity)) {
            Snackbar.make(rootView, R.string.msg_notification_permission_denied, Snackbar.LENGTH_LONG)
                    .setAction(R.string.action_open_settings, v -> PermissionUtil.openAppSettings(activity))
                    .show();
        } else {
            DialogUtil.showErrorSnackbar(
                    rootView, activity.getString(R.string.msg_notification_permission_denied));
        }
    }

    @SuppressLint("UnsafeOptInUsageError")
    public static void initDashboardNotifications(Activity activity,
                                                  MaterialToolbar toolbar,
                                                  ActivityResultLauncher<String> permissionLauncher) {
        ensureNotificationChannel(activity);
        syncFcmToken();
        requestPermissionIfNeeded(activity, permissionLauncher);

        if (toolbar != null) {
            toolbar.inflateMenu(R.menu.menu_toolbar_notifications);
            toolbar.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == R.id.action_notifications) {
                    activity.startActivity(new Intent(activity, NotificationsActivity.class));
                    return true;
                } else if (item.getItemId() == R.id.action_featured_donors) {
                    activity.startActivity(new Intent(activity, FeaturedDonorsActivity.class));
                    return true;
                }
                return false;
            });

            if (activity instanceof AppCompatActivity) {
                AppCompatActivity appCompat = (AppCompatActivity) activity;
                NotificationViewModel notifVm = new ViewModelProvider(appCompat).get(NotificationViewModel.class);
                BadgeDrawable badge = BadgeDrawable.create(activity);
                badge.setVisible(false);
                toolbar.post(() -> BadgeUtils.attachBadgeDrawable(badge, toolbar, R.id.action_notifications));
                notifVm.getUnreadCount().observe(appCompat, count -> {
                    int unread = count != null ? count : 0;
                    badge.setNumber(unread);
                    badge.setVisible(unread > 0);
                });
            }
        }
    }

    public static void syncFcmToken() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }
        FirebaseMessaging.getInstance().getToken().addOnSuccessListener(token -> {
            if (token != null && !token.isEmpty()) {
                FirebaseFirestore.getInstance()
                        .collection(Constants.COLLECTION_USERS)
                        .document(user.getUid())
                        .update("fcmToken", token);
            }
        });
    }

    /**
     * Builds the target screen Intent for a notification tap (used by both FCM and in-app list).
     */
    public static Intent buildDeepLinkIntent(Context context, String type, String donationId) {
        PreferenceManager prefs = new PreferenceManager(context);
        String cachedRole = prefs.getCachedRole();

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            return new Intent(context, SplashActivity.class);
        }

        if ((Constants.NOTIF_TYPE_NEW_DONATION.equals(type)
                || Constants.NOTIF_TYPE_EXPIRY_SOON.equals(type)
                || Constants.NOTIF_TYPE_URGENT_EXPIRY.equals(type)
                || Constants.NOTIF_TYPE_CRITICAL_EXPIRY.equals(type)
                || Constants.NOTIF_TYPE_FOOD_EXPIRED.equals(type))
                && donationId != null && !donationId.isEmpty()) {
            Class<?> target = Constants.ROLE_DONOR.equals(cachedRole)
                    ? DonorDonationDetailActivity.class
                    : NgoDonationDetailActivity.class;
            Intent intent = new Intent(context, target);
            intent.putExtra(Constants.EXTRA_DONATION_ID, donationId);
            return intent;
        }

        if ((Constants.NOTIF_TYPE_DONATION_ACCEPTED.equals(type)
                || Constants.NOTIF_TYPE_DONATION_STATUS.equals(type)
                || Constants.NOTIF_TYPE_FOOD_REQUEST.equals(type)
                || Constants.NOTIF_TYPE_REQUEST_ACCEPTED.equals(type)
                || Constants.NOTIF_TYPE_REQUEST_REJECTED.equals(type))
                && donationId != null && !donationId.isEmpty()) {
            Class<?> target = isCollectorRole(cachedRole)
                    ? NgoDonationDetailActivity.class
                    : DonorDonationDetailActivity.class;
            Intent intent = new Intent(context, target);
            intent.putExtra(Constants.EXTRA_DONATION_ID, donationId);
            return intent;
        }

        if (Constants.NOTIF_TYPE_NGO_APPROVAL.equals(type)) {
            Intent intent = new Intent(context, SplashActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            return intent;
        }

        return new Intent(context, NotificationsActivity.class);
    }

    /**
     * Resolves the secondary screen to push above the role's dashboard when deep-linking from Splash/FCM.
     * Returns null when the dashboard itself is the final destination.
     */
    public static Intent buildDeepLinkTargetForDashboard(Context context,
                                                         String role,
                                                         String type,
                                                         String donationId) {
        if ((Constants.NOTIF_TYPE_NEW_DONATION.equals(type)
                || Constants.NOTIF_TYPE_EXPIRY_SOON.equals(type)
                || Constants.NOTIF_TYPE_URGENT_EXPIRY.equals(type)
                || Constants.NOTIF_TYPE_CRITICAL_EXPIRY.equals(type)
                || Constants.NOTIF_TYPE_FOOD_EXPIRED.equals(type))
                && donationId != null && !donationId.isEmpty()) {
            Class<?> target = Constants.ROLE_DONOR.equals(role)
                    ? DonorDonationDetailActivity.class
                    : NgoDonationDetailActivity.class;
            Intent intent = new Intent(context, target);
            intent.putExtra(Constants.EXTRA_DONATION_ID, donationId);
            return intent;
        }

        if ((Constants.NOTIF_TYPE_DONATION_ACCEPTED.equals(type)
                || Constants.NOTIF_TYPE_DONATION_STATUS.equals(type)
                || Constants.NOTIF_TYPE_FOOD_REQUEST.equals(type)
                || Constants.NOTIF_TYPE_REQUEST_ACCEPTED.equals(type)
                || Constants.NOTIF_TYPE_REQUEST_REJECTED.equals(type))
                && donationId != null && !donationId.isEmpty()) {
            Class<?> target = isCollectorRole(role)
                    ? NgoDonationDetailActivity.class
                    : DonorDonationDetailActivity.class;
            Intent intent = new Intent(context, target);
            intent.putExtra(Constants.EXTRA_DONATION_ID, donationId);
            return intent;
        }

        if (Constants.NOTIF_TYPE_NGO_APPROVAL.equals(type)) {
            return null;
        }

        return new Intent(context, NotificationsActivity.class);
    }

    /**
     * Builds a PendingIntent with a proper dashboard back stack for foreground FCM notifications.
     */
    public static PendingIntent buildDeepLinkPendingIntent(Context context,
                                                           String type,
                                                           String donationId,
                                                           int requestCode) {
        PreferenceManager prefs = new PreferenceManager(context);
        String cachedRole = prefs.getCachedRole();

        if (FirebaseAuth.getInstance().getCurrentUser() == null
                || cachedRole == null
                || Constants.NOTIF_TYPE_NGO_APPROVAL.equals(type)) {
            Intent splashIntent = new Intent(context, SplashActivity.class);
            splashIntent.putExtra(Constants.EXTRA_DEEP_LINK_TYPE, type);
            splashIntent.putExtra(Constants.EXTRA_DEEP_LINK_DONATION_ID, donationId);
            splashIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            return PendingIntent.getActivity(
                    context,
                    requestCode,
                    splashIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
        }

        Intent dashboardIntent;
        if (Constants.ROLE_DONOR.equals(cachedRole)) {
            dashboardIntent = new Intent(context, DonorDashboardActivity.class);
        } else if (isCollectorRole(cachedRole)) {
            dashboardIntent = new Intent(context, NgoDashboardActivity.class);
        } else {
            dashboardIntent = new Intent(context, AdminDashboardActivity.class);
        }
        dashboardIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        TaskStackBuilder stackBuilder = TaskStackBuilder.create(context);
        stackBuilder.addNextIntent(dashboardIntent);

        Intent detailIntent = buildDeepLinkTargetForDashboard(context, cachedRole, type, donationId);
        if (detailIntent != null) {
            stackBuilder.addNextIntent(detailIntent);
        }

        return stackBuilder.getPendingIntent(
                requestCode,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private static boolean isCollectorRole(String role) {
        return Constants.ROLE_NGO.equals(role) || Constants.ROLE_RECEIVER.equals(role);
    }
}
