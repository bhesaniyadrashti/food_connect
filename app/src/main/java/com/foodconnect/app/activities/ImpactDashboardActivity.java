package com.foodconnect.app.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ActivityImpactDashboardBinding;
import com.foodconnect.app.fragments.ImpactDashboardFragment;

/**
 * Host Activity presenting the role-appropriate Food Donation Impact Dashboard
 * for Donors, NGOs, Receivers, or Admins.
 */
public class ImpactDashboardActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityImpactDashboardBinding binding = ActivityImpactDashboardBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.impactFragmentContainer, new ImpactDashboardFragment())
                    .commit();
        }
    }
}
