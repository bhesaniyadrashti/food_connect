package com.foodconnect.app.utils;

import android.app.Activity;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.foodconnect.app.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Reusable UI dialog, Snackbar, and double-click prevention utilities.
 */
public final class DialogUtil {

    private DialogUtil() {
    }

    /**
     * Creates a non-cancelable Material loading dialog with a custom message.
     */
    public static AlertDialog createLoadingDialog(Activity activity, String message) {
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_loading, null);
        TextView tvMessage = view.findViewById(R.id.tvLoadingMessage);
        tvMessage.setText(message != null ? message : activity.getString(R.string.loading_please_wait));

        return new MaterialAlertDialogBuilder(activity)
                .setView(view)
                .setCancelable(false)
                .create();
    }

    public static void showErrorSnackbar(View rootView, String message) {
        if (rootView != null && message != null) {
            Snackbar.make(rootView, message, Snackbar.LENGTH_LONG).show();
        }
    }

    public static void showSuccessSnackbar(View rootView, String message) {
        if (rootView != null && message != null) {
            Snackbar.make(rootView, message, Snackbar.LENGTH_LONG).show();
        }
    }

    /**
     * Attaches a debounced click listener to prevent rapid double-clicks on action buttons.
     */
    public static void setSafeOnClickListener(View view, View.OnClickListener listener) {
        view.setOnClickListener(new View.OnClickListener() {
            private long lastClickTime = 0L;

            @Override
            public void onClick(View v) {
                long now = SystemClock.elapsedRealtime();
                if (now - lastClickTime < Constants.CLICK_DEBOUNCE_MS) {
                    return;
                }
                lastClickTime = now;
                listener.onClick(v);
            }
        });
    }

    /**
     * Clears a TextInputLayout error automatically as soon as the user modifies the field.
     */
    public static void clearErrorOnType(TextInputLayout layout, EditText editText) {
        editText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                layout.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }
}
