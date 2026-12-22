package com.foodconnect.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.foodconnect.app.R;
import com.foodconnect.app.adapters.FeaturedDonorAdapter;
import com.foodconnect.app.databinding.ActivityFeaturedDonorsBinding;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.DonorLeaderboardUtil;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

/**
 * Displays organic Featured Donors & Leaderboards across 5 categories:
 * Featured, Top Food Donors, Most Active Restaurants, Highest-Rated Donors, Monthly Champions.
 */
public class FeaturedDonorsActivity extends AppCompatActivity {

    private ActivityFeaturedDonorsBinding binding;
    private FeaturedDonorAdapter adapter;
    private final List<User> allUsers = new ArrayList<>();
    private final List<Donation> allDonations = new ArrayList<>();
    private int selectedTab = DonorLeaderboardUtil.TAB_FEATURED;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityFeaturedDonorsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.toolbar.setNavigationOnClickListener(v -> finish());

        adapter = new FeaturedDonorAdapter(donor -> {
            if (donor.getUid() != null) {
                Intent intent = new Intent(this, UserProfileActivity.class);
                intent.putExtra(Constants.EXTRA_USER_ID, donor.getUid());
                startActivity(intent);
            }
        });
        binding.rvLeaderboard.setLayoutManager(new LinearLayoutManager(this));
        binding.rvLeaderboard.setAdapter(adapter);

        setupTabs();
        loadLeaderboardData();
    }

    private void setupTabs() {
        int[] titles = {
                R.string.tab_featured_donors,
                R.string.tab_top_donors,
                R.string.tab_active_restaurants,
                R.string.tab_highest_rated,
                R.string.tab_monthly_champions
        };
        for (int titleRes : titles) {
            binding.tabLayoutLeaderboard.addTab(binding.tabLayoutLeaderboard.newTab().setText(titleRes));
        }
        binding.tabLayoutLeaderboard.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                selectedTab = tab.getPosition();
                renderTab();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
    }

    private void loadLeaderboardData() {
        binding.progressBar.setVisibility(View.VISIBLE);
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection(Constants.COLLECTION_USERS)
                .get()
                .addOnSuccessListener(userSnap -> {
                    allUsers.clear();
                    for (DocumentSnapshot doc : userSnap.getDocuments()) {
                        User u = doc.toObject(User.class);
                        if (u != null) {
                            u.setUid(doc.getId());
                            allUsers.add(u);
                        }
                    }
                    db.collection(Constants.COLLECTION_DONATIONS)
                            .get()
                            .addOnSuccessListener(donSnap -> {
                                binding.progressBar.setVisibility(View.GONE);
                                allDonations.clear();
                                for (DocumentSnapshot doc : donSnap.getDocuments()) {
                                    Donation d = doc.toObject(Donation.class);
                                    if (d != null) {
                                        d.setId(doc.getId());
                                        allDonations.add(d);
                                    }
                                }
                                renderTab();
                            })
                            .addOnFailureListener(e -> {
                                binding.progressBar.setVisibility(View.GONE);
                                renderTab();
                            });
                })
                .addOnFailureListener(e -> {
                    binding.progressBar.setVisibility(View.GONE);
                    DialogUtil.showErrorSnackbar(binding.getRoot(),
                            e.getLocalizedMessage() != null ? e.getLocalizedMessage() : getString(R.string.error_generic));
                });
    }

    private void renderTab() {
        List<DonorLeaderboardUtil.RankedDonor> ranked = DonorLeaderboardUtil.buildLeaderboard(
                allUsers, allDonations, selectedTab, System.currentTimeMillis());
        adapter.setItems(ranked);
        binding.rvLeaderboard.setVisibility(ranked.isEmpty() ? View.GONE : View.VISIBLE);
        binding.layoutEmpty.setVisibility(ranked.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
