package com.foodconnect.app.utils;

import android.app.Activity;
import android.content.Intent;

import com.foodconnect.app.R;
import com.foodconnect.app.activities.AdminDashboardActivity;
import com.foodconnect.app.activities.DonorDashboardActivity;
import com.foodconnect.app.activities.LoginActivity;
import com.foodconnect.app.activities.NgoDashboardActivity;
import com.foodconnect.app.activities.PendingApprovalActivity;
import com.foodconnect.app.models.User;
import com.foodconnect.app.viewmodels.AuthViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Centralizes role-based post-authentication routing across Splash, Login, and PendingApproval.
 */
public final class RoleRouter {

    private RoleRouter() {
    }

    public static void navigateForUser(Activity activity, User user, PreferenceManager prefs) {
        navigateForUser(activity, user, prefs, null, null);
    }

    public static void navigateForUser(Activity activity,
                                       User user,
                                       PreferenceManager prefs,
                                       String deepLinkType,
                                       String deepLinkDonationId) {
        if (user == null) {
            openCleared(activity, new Intent(activity, LoginActivity.class));
            return;
        }

        if (user.isBlocked()) {
            Intent intent = new Intent(activity, PendingApprovalActivity.class);
            intent.putExtra(Constants.EXTRA_ACCOUNT_STATE, Constants.STATE_BLOCKED);
            openCleared(activity, intent);
            return;
        }

        String role = user.getRole();
        if (Constants.ROLE_NGO.equals(role) && !user.isApproved()) {
            Intent intent = new Intent(activity, PendingApprovalActivity.class);
            if (user.isNgoRejected()) {
                intent.putExtra(Constants.EXTRA_ACCOUNT_STATE, Constants.STATE_REJECTED_NGO);
                intent.putExtra(Constants.EXTRA_REJECTION_REASON, user.getRejectionReason());
            } else {
                intent.putExtra(Constants.EXTRA_ACCOUNT_STATE, Constants.STATE_PENDING_NGO);
            }
            openCleared(activity, intent);
            return;
        }

        prefs.setCachedRole(role);

        Intent target;
        if (Constants.ROLE_DONOR.equals(role)) {
            target = new Intent(activity, DonorDashboardActivity.class);
        } else if (Constants.ROLE_NGO.equals(role) || Constants.ROLE_RECEIVER.equals(role)) {
            target = new Intent(activity, NgoDashboardActivity.class);
        } else if (Constants.ROLE_ADMIN.equals(role)) {
            target = new Intent(activity, AdminDashboardActivity.class);
        } else {
            openCleared(activity, new Intent(activity, LoginActivity.class));
            return;
        }

        if (deepLinkType != null && !deepLinkType.isEmpty()) {
            Intent deepLinkTarget = NotificationHelper.buildDeepLinkTargetForDashboard(
                    activity, role, deepLinkType, deepLinkDonationId);
            if (deepLinkTarget != null) {
                target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                activity.startActivities(new Intent[]{target, deepLinkTarget});
                activity.finish();
                return;
            }
        }

        openCleared(activity, target);
    }

    public static void openCleared(Activity activity, Intent intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }

    public static void confirmAndLogout(Activity activity, AuthViewModel authViewModel, PreferenceManager prefs) {
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.msg_logout_confirm_title)
                .setMessage(R.string.msg_logout_confirm_body)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> {
                    authViewModel.logout();
                    prefs.clearSessionData();
                    openCleared(activity, new Intent(activity, LoginActivity.class));
                })
                .show();
    }
}
