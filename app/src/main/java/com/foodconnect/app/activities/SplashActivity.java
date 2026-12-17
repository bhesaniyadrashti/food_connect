package com.foodconnect.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ActivitySplashBinding;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.PreferenceManager;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.utils.RoleRouter;
import com.foodconnect.app.viewmodels.AuthViewModel;

/**
 * Entry point activity that routes to Onboarding, Login, or the user's role dashboard.
 */
public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_DELAY_MS = 1200L;

    private ActivitySplashBinding binding;
    private AuthViewModel authViewModel;
    private PreferenceManager preferenceManager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable routeRunnable;

    private String deepLinkType;
    private String deepLinkDonationId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySplashBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        extractDeepLinkExtras();

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        preferenceManager = new PreferenceManager(this);

        routeRunnable = this::decideNextScreen;
        handler.postDelayed(routeRunnable, SPLASH_DELAY_MS);
    }

    private void extractDeepLinkExtras() {
        Intent intent = getIntent();
        if (intent == null) {
            return;
        }
        deepLinkType = intent.getStringExtra(Constants.EXTRA_DEEP_LINK_TYPE);
        if (deepLinkType == null || deepLinkType.isEmpty()) {
            // Extras delivered directly by FCM system tray when app was in background/killed
            deepLinkType = intent.getStringExtra("type");
        }
        deepLinkDonationId = intent.getStringExtra(Constants.EXTRA_DEEP_LINK_DONATION_ID);
        if (deepLinkDonationId == null || deepLinkDonationId.isEmpty()) {
            deepLinkDonationId = intent.getStringExtra("donationId");
        }
    }

    private void decideNextScreen() {
        if (isFinishing() || isDestroyed()) {
            return;
        }

        if (!preferenceManager.isOnboardingCompleted()) {
            RoleRouter.openCleared(this, new Intent(this, OnboardingActivity.class));
            return;
        }

        if (authViewModel.getCurrentFirebaseUser() == null) {
            RoleRouter.openCleared(this, new Intent(this, LoginActivity.class));
            return;
        }

        if (!NetworkUtil.isNetworkAvailable(this)) {
            Toast.makeText(this, R.string.error_no_internet, Toast.LENGTH_SHORT).show();
            RoleRouter.openCleared(this, new Intent(this, LoginActivity.class));
            return;
        }

        authViewModel.fetchCurrentUserProfile().observe(this, resource -> {
            if (resource.status == Resource.Status.LOADING) {
                return;
            }
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                RoleRouter.navigateForUser(
                        this, resource.data, preferenceManager, deepLinkType, deepLinkDonationId);
            } else {
                RoleRouter.openCleared(this, new Intent(this, LoginActivity.class));
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (routeRunnable != null) {
            handler.removeCallbacks(routeRunnable);
        }
    }
}
