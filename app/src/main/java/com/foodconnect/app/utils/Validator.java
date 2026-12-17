package com.foodconnect.app.utils;

import android.content.Context;
import android.text.TextUtils;
import android.util.Patterns;

import com.foodconnect.app.R;

import java.util.regex.Pattern;

/**
 * Input validation helper returning localized error strings (or null if valid)
 * suitable for TextInputLayout.setError().
 */
public final class Validator {

    private static final Pattern NAME_PATTERN = Pattern.compile("^[A-Za-z ]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[6-9][0-9]{9}$");
    // At least 8 chars, 1 uppercase, 1 lowercase, 1 digit, 1 special character
    private static final Pattern PASSWORD_PATTERN = Pattern.compile(
            "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9\\s]).{8,}$"
    );

    private Validator() {
    }

    public static String validateName(Context context, String name) {
        String trimmed = name == null ? "" : name.trim();
        if (TextUtils.isEmpty(trimmed)) {
            return context.getString(R.string.error_name_required);
        }
        if (trimmed.length() < 3) {
            return context.getString(R.string.error_name_min);
        }
        if (!NAME_PATTERN.matcher(trimmed).matches()) {
            return context.getString(R.string.error_name_invalid);
        }
        return null;
    }

    public static String validateEmail(Context context, String email) {
        String trimmed = email == null ? "" : email.trim();
        if (TextUtils.isEmpty(trimmed)) {
            return context.getString(R.string.error_email_required);
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()) {
            return context.getString(R.string.error_email_invalid);
        }
        return null;
    }

    public static String validatePhone(Context context, String phone) {
        String trimmed = phone == null ? "" : phone.trim();
        if (TextUtils.isEmpty(trimmed)) {
            return context.getString(R.string.error_phone_required);
        }
        if (!PHONE_PATTERN.matcher(trimmed).matches()) {
            return context.getString(R.string.error_phone_invalid);
        }
        return null;
    }

    public static String validatePassword(Context context, String password) {
        if (TextUtils.isEmpty(password)) {
            return context.getString(R.string.error_password_required);
        }
        if (!PASSWORD_PATTERN.matcher(password).matches()) {
            return context.getString(R.string.error_password_weak);
        }
        return null;
    }

    public static String validateLoginPassword(Context context, String password) {
        if (TextUtils.isEmpty(password)) {
            return context.getString(R.string.error_password_required);
        }
        return null;
    }

    public static String validateConfirmPassword(Context context, String password, String confirmPassword) {
        if (TextUtils.isEmpty(confirmPassword)) {
            return context.getString(R.string.error_confirm_password_required);
        }
        if (!TextUtils.equals(password, confirmPassword)) {
            return context.getString(R.string.error_password_mismatch);
        }
        return null;
    }

    public static String validateRegNo(Context context, String regNo) {
        String trimmed = regNo == null ? "" : regNo.trim();
        if (TextUtils.isEmpty(trimmed)) {
            return context.getString(R.string.error_reg_no_required);
        }
        return null;
    }

    public static String validateAddress(Context context, String address) {
        String trimmed = address == null ? "" : address.trim();
        if (TextUtils.isEmpty(trimmed)) {
            return context.getString(R.string.error_address_required);
        }
        if (trimmed.length() < 5) {
            return context.getString(R.string.error_address_short);
        }
        return null;
    }

    public static String validateDonationTitle(Context context, String title) {
        String trimmed = title == null ? "" : title.trim();
        if (TextUtils.isEmpty(trimmed)) {
            return context.getString(R.string.error_donation_title_required);
        }
        if (trimmed.length() < 3) {
            return context.getString(R.string.error_donation_title_short);
        }
        return null;
    }

    public static String validateDonationDescription(Context context, String description) {
        String trimmed = description == null ? "" : description.trim();
        if (TextUtils.isEmpty(trimmed)) {
            return context.getString(R.string.error_donation_desc_required);
        }
        return null;
    }

    public static String validateDonationQuantity(Context context, String quantityText) {
        String trimmed = quantityText == null ? "" : quantityText.trim();
        if (TextUtils.isEmpty(trimmed)) {
            return context.getString(R.string.error_quantity_required);
        }
        try {
            int qty = Integer.parseInt(trimmed);
            if (qty <= 0) {
                return context.getString(R.string.error_quantity_positive);
            }
        } catch (NumberFormatException e) {
            return context.getString(R.string.error_quantity_positive);
        }
        return null;
    }

    public static String validateExpiryTime(Context context, long packedTimeMs, long expiryTimeMs) {
        if (packedTimeMs <= 0L) {
            return context.getString(R.string.error_packed_time_required);
        }
        if (expiryTimeMs <= 0L) {
            return context.getString(R.string.error_expiry_time_required);
        }
        long now = System.currentTimeMillis();
        if (expiryTimeMs <= now) {
            return context.getString(R.string.error_expiry_future);
        }
        if (expiryTimeMs <= packedTimeMs) {
            return context.getString(R.string.error_expiry_after_packed);
        }
        return null;
    }

    public static String validateNonEmptyText(Context context, String value, int errorResId) {
        String trimmed = value == null ? "" : value.trim();
        if (TextUtils.isEmpty(trimmed)) {
            return context.getString(errorResId);
        }
        return null;
    }
}
