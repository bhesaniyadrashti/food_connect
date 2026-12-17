package com.foodconnect.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.viewpager2.widget.ViewPager2;

import com.foodconnect.app.R;
import com.foodconnect.app.adapters.OnboardingAdapter;
import com.foodconnect.app.databinding.ActivityOnboardingBinding;
import com.foodconnect.app.models.OnboardingItem;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.PreferenceManager;
import com.foodconnect.app.utils.RoleRouter;

import java.util.Arrays;
import java.util.List;

/**
 * 3-slide onboarding walkthrough introducing FoodConnect to first-time users.
 */
public class OnboardingActivity extends AppCompatActivity {

    private ActivityOnboardingBinding binding;
    private PreferenceManager preferenceManager;
    private List<OnboardingItem> onboardingItems;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityOnboardingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        preferenceManager = new PreferenceManager(this);

        onboardingItems = Arrays.asList(
                new OnboardingItem(
                        R.string.onboarding_title_1,
                        R.string.onboarding_desc_1,
                        R.drawable.ic_onboarding_share
                ),
                new OnboardingItem(
                        R.string.onboarding_title_2,
                        R.string.onboarding_desc_2,
                        R.drawable.ic_onboarding_connect
                ),
                new OnboardingItem(
                        R.string.onboarding_title_3,
                        R.string.onboarding_desc_3,
                        R.drawable.ic_onboarding_impact
                )
        );

        OnboardingAdapter adapter = new OnboardingAdapter(onboardingItems);
        binding.viewPagerOnboarding.setAdapter(adapter);
        setupIndicators(onboardingItems.size());
        updateIndicatorState(0);

        binding.viewPagerOnboarding.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                updateIndicatorState(position);
                boolean isLast = position == onboardingItems.size() - 1;
                binding.btnNext.setText(isLast ? R.string.onboarding_get_started : R.string.onboarding_next);
            }
        });

        DialogUtil.setSafeOnClickListener(binding.btnSkip, v -> completeOnboarding());
        DialogUtil.setSafeOnClickListener(binding.btnNext, v -> {
            int current = binding.viewPagerOnboarding.getCurrentItem();
            if (current < onboardingItems.size() - 1) {
                binding.viewPagerOnboarding.setCurrentItem(current + 1, true);
            } else {
                completeOnboarding();
            }
        });
    }

    private void setupIndicators(int count) {
        binding.layoutIndicators.removeAllViews();
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(8, 0, 8, 0);

        for (int i = 0; i < count; i++) {
            ImageView dot = new ImageView(this);
            dot.setLayoutParams(params);
            dot.setImageDrawable(ContextCompat.getDrawable(this, R.drawable.bg_dot_inactive));
            binding.layoutIndicators.addView(dot);
        }
    }

    private void updateIndicatorState(int activePosition) {
        int childCount = binding.layoutIndicators.getChildCount();
        for (int i = 0; i < childCount; i++) {
            ImageView dot = (ImageView) binding.layoutIndicators.getChildAt(i);
            int drawableRes = (i == activePosition)
                    ? R.drawable.bg_dot_active
                    : R.drawable.bg_dot_inactive;
            dot.setImageDrawable(ContextCompat.getDrawable(this, drawableRes));
        }
    }

    private void completeOnboarding() {
        preferenceManager.setOnboardingCompleted(true);
        RoleRouter.openCleared(this, new Intent(this, LoginActivity.class));
    }
}
