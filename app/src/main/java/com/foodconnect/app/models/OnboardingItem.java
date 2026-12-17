package com.foodconnect.app.models;

import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;

/**
 * UI model for a single onboarding slide.
 */
public class OnboardingItem {
    @StringRes
    private final int titleRes;
    @StringRes
    private final int descriptionRes;
    @DrawableRes
    private final int imageRes;

    public OnboardingItem(@StringRes int titleRes,
                          @StringRes int descriptionRes,
                          @DrawableRes int imageRes) {
        this.titleRes = titleRes;
        this.descriptionRes = descriptionRes;
        this.imageRes = imageRes;
    }

    @StringRes
    public int getTitleRes() {
        return titleRes;
    }

    @StringRes
    public int getDescriptionRes() {
        return descriptionRes;
    }

    @DrawableRes
    public int getImageRes() {
        return imageRes;
    }
}
