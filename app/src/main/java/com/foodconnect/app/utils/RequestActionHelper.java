package com.foodconnect.app.utils;

import android.text.InputType;
import android.widget.EditText;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.FragmentActivity;

import com.foodconnect.app.R;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import com.google.firebase.Timestamp;

import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;

/**
 * Shared UI helpers for scheduling food pickup slots across Donor, NGO, and Receiver screens.
 */
public final class RequestActionHelper {

    public interface OnPickupSlotSelectedListener {
        void onSlotSelected(Timestamp pickupTimestamp, String formattedSlot);
    }

    public interface OnReceiptQuantityConfirmedListener {
        void onQuantityConfirmed(int actualReceivedQty);
    }

    private RequestActionHelper() {
    }

    public static void pickPickupSlot(FragmentActivity activity, OnPickupSlotSelectedListener listener) {
        MaterialDatePicker<Long> datePicker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.btn_schedule_pickup)
                .setSelection(MaterialDatePicker.todayInUtcMilliseconds())
                .build();

        datePicker.addOnPositiveButtonClickListener(utcSelection -> {
            Calendar utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            utcCal.setTimeInMillis(utcSelection);

            Calendar now = Calendar.getInstance();
            MaterialTimePicker timePicker = new MaterialTimePicker.Builder()
                    .setTimeFormat(TimeFormat.CLOCK_12H)
                    .setHour(now.get(Calendar.HOUR_OF_DAY))
                    .setMinute(now.get(Calendar.MINUTE))
                    .setTitleText(R.string.btn_schedule_pickup)
                    .build();

            timePicker.addOnPositiveButtonClickListener(v -> {
                Calendar localCal = Calendar.getInstance();
                localCal.set(
                        utcCal.get(Calendar.YEAR),
                        utcCal.get(Calendar.MONTH),
                        utcCal.get(Calendar.DAY_OF_MONTH),
                        timePicker.getHour(),
                        timePicker.getMinute(),
                        0
                );
                localCal.set(Calendar.MILLISECOND, 0);
                long millis = localCal.getTimeInMillis();
                if (listener != null) {
                    listener.onSlotSelected(new Timestamp(new Date(millis)), DateUtil.formatMillis(millis));
                }
            });
            timePicker.show(activity.getSupportFragmentManager(), "PICKUP_TIME_PICKER");
        });

        datePicker.show(activity.getSupportFragmentManager(), "PICKUP_DATE_PICKER");
    }

    /**
     * Prompts the NGO or Receiver to confirm the exact quantity received (1 .. maxAcceptedQty).
     */
    public static void showConfirmReceiptDialog(FragmentActivity activity,
                                                int maxAcceptedQty,
                                                String unit,
                                                OnReceiptQuantityConfirmedListener listener) {
        final EditText input = new EditText(activity);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(maxAcceptedQty));
        input.setHint(activity.getString(R.string.hint_actual_received_qty, unit));
        int pad = activity.getResources().getDimensionPixelSize(R.dimen.spacing_md);
        input.setPadding(pad, pad, pad, pad);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.title_confirm_received)
                .setMessage(activity.getString(R.string.hint_actual_received_qty, unit)
                        + " (Max: " + maxAcceptedQty + " " + unit + ")")
                .setView(input)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.btn_confirm_received, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String raw = input.getText() != null ? input.getText().toString().trim() : "";
            int qty;
            try {
                qty = Integer.parseInt(raw);
            } catch (NumberFormatException e) {
                qty = -1;
            }
            if (qty < 1 || qty > maxAcceptedQty) {
                input.setError(activity.getString(R.string.error_received_qty_range, maxAcceptedQty, unit));
                return;
            }
            dialog.dismiss();
            if (listener != null) {
                listener.onQuantityConfirmed(qty);
            }
        }));
        dialog.show();
    }
}
