package com.foodconnect.app.activities;

import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.MutableLiveData;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.foodconnect.app.R;
import com.foodconnect.app.adapters.ReviewAdapter;
import com.foodconnect.app.databinding.ActivityUserProfileBinding;
import com.foodconnect.app.models.Review;
import com.foodconnect.app.models.User;
import com.foodconnect.app.repositories.ReviewRepository;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;

/**
 * Displays the public profile of an Individual Donor, Business Donor (Hotel/Restaurant),
 * NGO, or Receiver along with verification badge, donation statistics, and all reviews.
 */
public class UserProfileActivity extends AppCompatActivity {

    private ActivityUserProfileBinding binding;
    private ReviewRepository reviewRepository;
    private ReviewAdapter reviewAdapter;
    private ListenerRegistration reviewListener;
    private final MutableLiveData<Resource<List<Review>>> reviewsLiveData = new MutableLiveData<>();
    private String targetUserId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityUserProfileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        targetUserId = getIntent().getStringExtra(Constants.EXTRA_USER_ID);
        if (targetUserId == null || targetUserId.trim().isEmpty()) {
            finish();
            return;
        }

        reviewAdapter = new ReviewAdapter();
        binding.rvReviews.setLayoutManager(new LinearLayoutManager(this));
        binding.rvReviews.setAdapter(reviewAdapter);

        reviewRepository = new ReviewRepository();
        observeReviews();
        loadUserProfile();
    }

    private void loadUserProfile() {
        binding.progressBar.setVisibility(View.VISIBLE);
        FirebaseFirestore.getInstance()
                .collection(Constants.COLLECTION_USERS)
                .document(targetUserId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    binding.progressBar.setVisibility(View.GONE);
                    User user = snapshot.toObject(User.class);
                    if (user == null) {
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_generic));
                        return;
                    }
                    user.setUid(snapshot.getId());
                    bindUser(user);
                })
                .addOnFailureListener(e -> {
                    binding.progressBar.setVisibility(View.GONE);
                    DialogUtil.showErrorSnackbar(binding.getRoot(),
                            e.getLocalizedMessage() != null ? e.getLocalizedMessage() : getString(R.string.error_generic));
                });
    }

    private void bindUser(User user) {
        String identity = user.getDisplayIdentity();
        binding.tvIdentityName.setText(identity);
        binding.toolbar.setTitle(identity);

        if (user.isBusinessDonor()) {
            String bizType = user.getBusinessType() != null ? user.getBusinessType() : "";
            binding.tvBusinessSubInfo.setText(bizType.isEmpty()
                    ? user.getName()
                    : bizType + " • Contact: " + user.getName());
            binding.tvBusinessSubInfo.setVisibility(View.VISIBLE);
        } else {
            binding.tvBusinessSubInfo.setVisibility(View.GONE);
        }

        String roleText = user.getRole() != null ? user.getRole() : "";
        if (user.isBusinessDonor()) {
            roleText = user.getBusinessType() != null && !user.getBusinessType().isEmpty()
                    ? user.getBusinessType() + " Donor"
                    : "Business Donor";
        }
        binding.chipRole.setText(roleText);

        if (user.getVerificationBadge() != null && !user.getVerificationBadge().isEmpty()) {
            binding.chipVerifiedBadge.setText(user.getVerificationBadge());
            binding.chipVerifiedBadge.setVisibility(View.VISIBLE);
        } else {
            binding.chipVerifiedBadge.setVisibility(View.GONE);
        }

        binding.tvRatingSummary.setText(getString(
                R.string.label_rating_summary_format,
                user.getAverageRating(),
                user.getTotalReviews()));

        if (Constants.ROLE_DONOR.equals(user.getRole())) {
            binding.tvDonationStats.setText(getString(
                    R.string.label_stats_donations_format,
                    user.getTotalDonations(),
                    user.getCompletedDonations()));
            binding.tvDonationStats.setVisibility(View.VISIBLE);

            if (user.getTotalQuantityDonated() > 0) {
                binding.tvQuantityStats.setText(getString(
                        R.string.label_total_qty_donated_format,
                        user.getTotalQuantityDonated()));
                binding.tvQuantityStats.setVisibility(View.VISIBLE);
            } else {
                binding.tvQuantityStats.setVisibility(View.GONE);
            }
        } else {
            binding.tvDonationStats.setVisibility(View.GONE);
            binding.tvQuantityStats.setVisibility(View.GONE);
        }

        String avatarUrl = user.getEffectiveAvatarUrl();
        if (avatarUrl != null && !avatarUrl.isEmpty()) {
            Glide.with(this)
                    .load(avatarUrl)
                    .placeholder(R.drawable.ic_default_avatar)
                    .error(R.drawable.ic_default_avatar)
                    .circleCrop()
                    .into(binding.ivProfileAvatar);
        } else {
            binding.ivProfileAvatar.setImageResource(R.drawable.ic_default_avatar);
        }

        boolean hasDesc = user.getBusinessDescription() != null && !user.getBusinessDescription().trim().isEmpty();
        boolean hasAddr = !user.getEffectiveAddress().isEmpty();
        boolean hasCity = user.getCity() != null && !user.getCity().trim().isEmpty();

        if (hasDesc) {
            binding.tvBusinessDescription.setText(user.getBusinessDescription().trim());
            binding.tvBusinessDescription.setVisibility(View.VISIBLE);
        } else {
            binding.tvBusinessDescription.setVisibility(View.GONE);
        }

        if (hasAddr) {
            binding.tvUserAddress.setText(getString(R.string.label_member_address_format, user.getEffectiveAddress()));
            binding.tvUserAddress.setVisibility(View.VISIBLE);
        } else {
            binding.tvUserAddress.setVisibility(View.GONE);
        }

        if (hasCity) {
            binding.tvUserCity.setText(getString(R.string.label_member_city_format, user.getCity().trim()));
            binding.tvUserCity.setVisibility(View.VISIBLE);
        } else {
            binding.tvUserCity.setVisibility(View.GONE);
        }

        binding.cardAboutSection.setVisibility(hasDesc || hasAddr || hasCity ? View.VISIBLE : View.GONE);
    }

    private void observeReviews() {
        reviewListener = reviewRepository.observeReviewsForUser(targetUserId, reviewsLiveData);
        reviewsLiveData.observe(this, resource -> {
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                reviewAdapter.setItems(resource.data);
                binding.tvEmptyReviews.setVisibility(resource.data.isEmpty() ? View.VISIBLE : View.GONE);
            } else if (resource.status == Resource.Status.ERROR) {
                binding.tvEmptyReviews.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (reviewListener != null) {
            reviewListener.remove();
        }
    }
}
