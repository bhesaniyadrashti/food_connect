package com.foodconnect.app.utils;

import android.content.Context;

import androidx.core.content.ContextCompat;

import com.foodconnect.app.R;

/**
 * Shared mapping from donation status to Material badge foreground colors.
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
            case Constants.STATUS_ACCEPTED:
                return ContextCompat.getColor(context, R.color.status_accepted);
            case Constants.STATUS_PICKED_UP:
                return ContextCompat.getColor(context, R.color.status_picked_up);
            case Constants.STATUS_COMPLETED:
                return ContextCompat.getColor(context, R.color.status_completed);
            case Constants.STATUS_CANCELLED:
                return ContextCompat.getColor(context, R.color.status_cancelled);
            case Constants.STATUS_EXPIRED:
            default:
                return ContextCompat.getColor(context, R.color.status_expired);
        }
    }
}
