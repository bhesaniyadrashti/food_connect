package com.foodconnect.app.activities;

import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ActivityDonorDonationDetailBinding;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.DonationStatusUtil;
import com.foodconnect.app.utils.DonorActionHelper;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.viewmodels.DonorViewModel;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Locale;

/**
 * Displays complete details of a Donor's donation, accepting NGO contact details,
 * rating options for completed pickups, and Edit/Delete controls while Available.
 */
public class DonorDonationDetailActivity extends AppCompatActivity {

    private ActivityDonorDonationDetailBinding binding;
    private DonorViewModel donorViewModel;
    private AlertDialog loadingDialog;
    private String donationId;
    private Donation currentDonation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDonorDonationDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        donationId = getIntent().getStringExtra(Constants.EXTRA_DONATION_ID);
        if (donationId == null || donationId.isEmpty()) {
            finish();
            return;
        }

        donorViewModel = new ViewModelProvider(this).get(DonorViewModel.class);
        loadingDialog = DialogUtil.createLoadingDialog(this, getString(R.string.loading_please_wait));
        binding.toolbar.setNavigationOnClickListener(v -> finish());

        DialogUtil.setSafeOnClickListener(binding.btnEditDonation, v -> {
            Intent intent = new Intent(this, AddEditDonationActivity.class);
            intent.putExtra(Constants.EXTRA_DONATION_ID, donationId);
            startActivity(intent);
        });

        DialogUtil.setSafeOnClickListener(binding.btnDeleteDonation, v -> confirmDelete());
        DialogUtil.setSafeOnClickListener(binding.btnRateNgo, v -> openRatingDialog());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadDonationDetails();
    }

    private void loadDonationDetails() {
        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }

        donorViewModel.getDonationById(donationId).observe(this, res -> {
            if (res.status == Resource.Status.LOADING) {
                showLoading(true);
            } else if (res.status == Resource.Status.SUCCESS && res.data != null) {
                showLoading(false);
                bindDonation(res.data);
            } else if (res.status == Resource.Status.ERROR) {
                showLoading(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        res.message != null ? res.message : getString(R.string.error_generic));
            }
        });
    }

    private void bindDonation(Donation donation) {
        currentDonation = donation;

        String imageUrl = donation.getImageUrl();
        Glide.with(this)
                .load(imageUrl != null && !imageUrl.isEmpty() ? imageUrl : null)
                .placeholder(R.drawable.bg_food_placeholder)
                .fallback(R.drawable.bg_food_placeholder)
                .error(R.drawable.bg_food_placeholder)
                .centerCrop()
                .into(binding.ivFoodPhoto);

        binding.tvTitle.setText(donation.getTitle());
        binding.tvDescription.setText(donation.getDescription());
        binding.tvFoodMeta.setText(String.format(
                Locale.getDefault(),
                "%s  •  %s",
                donation.getFoodType(),
                getString(R.string.label_serves_format, donation.getQuantity())
        ));
        binding.tvPackedTime.setText(getString(
                R.string.label_packed_format, DateUtil.formatTimestamp(donation.getPackedTime())));
        binding.tvExpiryTime.setText(getString(
                R.string.label_expiry_format, DateUtil.formatTimestamp(donation.getExpiryTime())));
        binding.tvAddress.setText(donation.getAddress());

        binding.tvStatusBadge.setText(donation.getStatus());
        Drawable bg = binding.tvStatusBadge.getBackground();
        if (bg != null) {
            Drawable wrapped = DrawableCompat.wrap(bg.mutate());
            DrawableCompat.setTint(wrapped, DonationStatusUtil.getStatusColor(this, donation.getStatus()));
            binding.tvStatusBadge.setBackground(wrapped);
        }

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        boolean isOwner = currentUser != null && currentUser.getUid().equals(donation.getDonorId());

        boolean canModify = isOwner
                && Constants.STATUS_AVAILABLE.equals(donation.getStatus())
                && !DateUtil.isExpired(donation.getExpiryTime());
        binding.layoutOwnerActions.setVisibility(canModify ? View.VISIBLE : View.GONE);

        if (donation.getAcceptedBy() != null && !donation.getAcceptedBy().isEmpty()) {
            loadNgoContact(donation.getAcceptedBy());
        } else {
            binding.cardNgoDetails.setVisibility(View.GONE);
        }

        if (Constants.STATUS_COMPLETED.equals(donation.getStatus())) {
            if (donation.getNgoRating() > 0f) {
                binding.cardRating.setVisibility(View.VISIBLE);
                binding.ratingBarReadOnly.setVisibility(View.VISIBLE);
                binding.ratingBarReadOnly.setRating(donation.getNgoRating());
                binding.btnRateNgo.setVisibility(View.GONE);
                if (donation.getNgoReview() != null && !donation.getNgoReview().isEmpty()) {
                    binding.tvReviewText.setVisibility(View.VISIBLE);
                    binding.tvReviewText.setText(donation.getNgoReview());
                } else {
                    binding.tvReviewText.setVisibility(View.GONE);
                }
            } else if (isOwner) {
                binding.cardRating.setVisibility(View.VISIBLE);
                binding.ratingBarReadOnly.setVisibility(View.GONE);
                binding.tvReviewText.setVisibility(View.GONE);
                binding.btnRateNgo.setVisibility(View.VISIBLE);
            } else {
                binding.cardRating.setVisibility(View.GONE);
            }
        } else {
            binding.cardRating.setVisibility(View.GONE);
        }
    }

    private void loadNgoContact(String ngoUid) {
        donorViewModel.getNgoDetails(ngoUid).observe(this, res -> {
            if (res.status == Resource.Status.SUCCESS && res.data != null) {
                User ngo = res.data;
                binding.cardNgoDetails.setVisibility(View.VISIBLE);
                binding.tvNgoName.setText(ngo.getName());
                if (Constants.ROLE_RECEIVER.equals(ngo.getRole())) {
                    binding.tvNgoReg.setText(R.string.label_receiver_role);
                } else {
                    binding.tvNgoReg.setText(getString(R.string.label_ngo_reg_format,
                            ngo.getRegNo() != null && !ngo.getRegNo().isEmpty() ? ngo.getRegNo() : "-"));
                }
                binding.tvNgoPhone.setText(ngo.getPhone());
                binding.tvNgoEmail.setText(ngo.getEmail());

                DialogUtil.setSafeOnClickListener(binding.btnCallNgo, v -> {
                    if (ngo.getPhone() != null && !ngo.getPhone().isEmpty()) {
                        Intent dialIntent = new Intent(Intent.ACTION_DIAL,
                                Uri.parse("tel:" + ngo.getPhone()));
                        startActivity(dialIntent);
                    }
                });
            }
        });
    }

    private void confirmDelete() {
        DonorActionHelper.showDeleteConfirmDialog(this, () -> {
            if (!NetworkUtil.isNetworkAvailable(this)) {
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            donorViewModel.deleteDonation(donationId).observe(this, res -> {
                if (res.status == Resource.Status.LOADING) {
                    showLoading(true);
                } else if (res.status == Resource.Status.SUCCESS) {
                    showLoading(false);
                    Toast.makeText(this, R.string.msg_donation_deleted, Toast.LENGTH_SHORT).show();
                    finish();
                } else if (res.status == Resource.Status.ERROR) {
                    showLoading(false);
                    DialogUtil.showErrorSnackbar(binding.getRoot(),
                            res.message != null ? res.message : getString(R.string.error_generic));
                }
            });
        });
    }

    private void openRatingDialog() {
        if (currentDonation == null) {
            return;
        }
        DonorActionHelper.showRateNgoDialog(this, (rating, review) -> {
            if (!NetworkUtil.isNetworkAvailable(this)) {
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            donorViewModel.rateNgo(donationId, rating, review).observe(this, res -> {
                if (res.status == Resource.Status.LOADING) {
                    showLoading(true);
                } else if (res.status == Resource.Status.SUCCESS) {
                    showLoading(false);
                    Toast.makeText(this, R.string.msg_ngo_rated, Toast.LENGTH_SHORT).show();
                    loadDonationDetails();
                } else if (res.status == Resource.Status.ERROR) {
                    showLoading(false);
                    DialogUtil.showErrorSnackbar(binding.getRoot(),
                            res.message != null ? res.message : getString(R.string.error_generic));
                }
            });
        });
    }

    private void showLoading(boolean show) {
        if (loadingDialog == null) {
            return;
        }
        if (show && !loadingDialog.isShowing() && !isFinishing()) {
            loadingDialog.show();
        } else if (!show && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (loadingDialog != null && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
    }
}
