package com.foodconnect.app.utils;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Wrapper around SharedPreferences for persisting onboarding completion and cached user role.
 */
public class PreferenceManager {

    private final SharedPreferences prefs;

    public PreferenceManager(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(Constants.PREF_NAME, Context.MODE_PRIVATE);
    }

    public boolean isOnboardingCompleted() {
        return prefs.getBoolean(Constants.KEY_ONBOARDING_DONE, false);
    }

    public void setOnboardingCompleted(boolean completed) {
        prefs.edit().putBoolean(Constants.KEY_ONBOARDING_DONE, completed).apply();
    }

    public String getCachedRole() {
        return prefs.getString(Constants.KEY_USER_ROLE, null);
    }

    public void setCachedRole(String role) {
        prefs.edit().putString(Constants.KEY_USER_ROLE, role).apply();
    }

    public void clearSessionData() {
        prefs.edit().remove(Constants.KEY_USER_ROLE).apply();
    }
}
