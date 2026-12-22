package com.foodconnect.app.utils;

import android.content.Context;

import androidx.core.content.ContextCompat;

import com.foodconnect.app.R;

/**
 * Shared mapping from donation or request status to Material badge foreground colors.
 */
public final class DonationStatusUtil {

    private DonationStatusUtil() {
    }

    public static int getStatusColor(Context context, String status) {
        if (status == null) {
            return ContextCompat.getColor(context, R.color.status_expired);
        }
        switch (status) {
            case Constants.STATUS_AVAILABLE:
                return ContextCompat.getColor(context, R.color.status_available);
            case Constants.STATUS_REQUEST_RECEIVED:
            case Constants.REQ_STATUS_PENDING:
                return ContextCompat.getColor(context, R.color.md_theme_tertiary);
            case Constants.STATUS_PARTIALLY_RESERVED:
                return ContextCompat.getColor(context, R.color.md_theme_secondary);
            case Constants.STATUS_FULLY_RESERVED:
            case Constants.STATUS_ACCEPTED:
            case Constants.STATUS_PICKUP_SCHEDULED:
                return ContextCompat.getColor(context, R.color.status_accepted);
            case Constants.STATUS_PICKED_UP:
            case Constants.REQ_STATUS_HANDED_OVER:
            case Constants.REQ_STATUS_AWAITING_CONFIRMATION:
                return ContextCompat.getColor(context, R.color.status_picked_up);
            case Constants.STATUS_COMPLETED:
                return ContextCompat.getColor(context, R.color.status_completed);
            case Constants.STATUS_CANCELLED:
            case Constants.REQ_STATUS_REJECTED:
            case Constants.REQ_STATUS_UNAVAILABLE:
                return ContextCompat.getColor(context, R.color.status_cancelled);
            case Constants.STATUS_EXPIRED:
            default:
                return ContextCompat.getColor(context, R.color.status_expired);
        }
    }
}
