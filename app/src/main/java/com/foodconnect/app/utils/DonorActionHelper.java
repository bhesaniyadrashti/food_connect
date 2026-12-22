package com.foodconnect.app.utils;

import android.content.Context;
import android.view.LayoutInflater;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.DialogRateNgoBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Shared confirmation and rating dialogs for Donor actions across list and detail screens.
 */
public final class DonorActionHelper {

    public interface OnDeleteConfirmedListener {
        void onConfirmDelete();
    }

    public interface OnRateSubmittedListener {
        void onSubmitRating(float rating, String review);
    }

    private DonorActionHelper() {
    }

    public static void showDeleteConfirmDialog(Context context, OnDeleteConfirmedListener listener) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.dialog_delete_donation_title)
                .setMessage(R.string.dialog_delete_donation_body)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.btn_delete, (d, w) -> {
                    if (listener != null) {
                        listener.onConfirmDelete();
                    }
                })
                .show();
    }

    public static void showRateNgoDialog(Context context, OnRateSubmittedListener listener) {
        showRateUserDialog(context, R.string.dialog_rate_ngo_title, listener);
    }

    public static void showRateUserDialog(Context context, int titleResId, OnRateSubmittedListener listener) {
        DialogRateNgoBinding binding = DialogRateNgoBinding.inflate(LayoutInflater.from(context));

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(titleResId)
                .setView(binding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.btn_submit, null)
                .create();

        dialog.setOnShowListener(d ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                    float rating = binding.ratingBar.getRating();
                    if (rating < 1.0f) {
                        Toast.makeText(context, R.string.error_rating_required, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String review = binding.etReview.getText() == null
                            ? "" : binding.etReview.getText().toString().trim();
                    dialog.dismiss();
                    if (listener != null) {
                        listener.onSubmitRating(rating, review);
                    }
                })
        );
        dialog.show();
    }
}
