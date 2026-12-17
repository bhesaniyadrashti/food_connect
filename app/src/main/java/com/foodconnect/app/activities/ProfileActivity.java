package com.foodconnect.app.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ActivityProfileBinding;
import com.foodconnect.app.fragments.ProfileFragment;

/**
 * Standalone host activity for ProfileFragment so any dashboard or menu can open Profile directly.
 */
public class ProfileActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityProfileBinding binding = ActivityProfileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.toolbar.setNavigationOnClickListener(v -> finish());

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.profileFragmentContainer, new ProfileFragment())
                    .commit();
        }
    }
}
