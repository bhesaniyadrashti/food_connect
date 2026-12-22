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
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.foodconnect.app.R;
import com.foodconnect.app.adapters.FoodRequestAdapter;
import com.foodconnect.app.databinding.ActivityDonorDonationDetailBinding;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.User;
import com.foodconnect.app.repositories.ReviewRepository;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.DonationStatusUtil;
import com.foodconnect.app.utils.DonorActionHelper;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.RequestActionHelper;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.viewmodels.DonorViewModel;
import com.foodconnect.app.viewmodels.FoodRequestViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Displays complete details of a Donor's donation, quantity breakdown (Total/Reserved/Available),
 * incoming FoodRequests with atomic Accept/Reject/Pickup/Complete actions, and Edit/Delete controls.
 */
public class DonorDonationDetailActivity extends AppCompatActivity
        implements FoodRequestAdapter.OnRequestActionListener {

    private ActivityDonorDonationDetailBinding binding;
    private DonorViewModel donorViewModel;
    private FoodRequestViewModel foodRequestViewModel;
    private ReviewRepository reviewRepository;
    private FoodRequestAdapter requestAdapter;
    private AlertDialog loadingDialog;
    private String donationId;
    private Donation currentDonation;
    private List<FoodRequest> allIncomingRequests = Collections.emptyList();
    private int activeRequestFilterId = R.id.chipReqAll;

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
        foodRequestViewModel = new ViewModelProvider(this).get(FoodRequestViewModel.class);
        reviewRepository = new ReviewRepository();
        loadingDialog = DialogUtil.createLoadingDialog(this, getString(R.string.loading_please_wait));
        binding.toolbar.setNavigationOnClickListener(v -> finish());

        requestAdapter = new FoodRequestAdapter(true, this);
        binding.recyclerDonationRequests.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerDonationRequests.setAdapter(requestAdapter);

        DialogUtil.setSafeOnClickListener(binding.btnEditDonation, v -> {
            Intent intent = new Intent(this, AddEditDonationActivity.class);
            intent.putExtra(Constants.EXTRA_DONATION_ID, donationId);
            startActivity(intent);
        });

        DialogUtil.setSafeOnClickListener(binding.btnDeleteDonation, v -> confirmDelete());
        DialogUtil.setSafeOnClickListener(binding.btnRateNgo, v -> openLegacyRatingDialog());

        binding.chipGroupRequestFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            activeRequestFilterId = checkedIds.isEmpty() ? R.id.chipReqAll : checkedIds.get(0);
            applyRequestFilter();
        });

        observeIncomingRequests();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadDonationDetails();
    }

    private void observeIncomingRequests() {
        foodRequestViewModel.getRequestsForDonation(donationId).observe(this, res -> {
            if (res.status == Resource.Status.SUCCESS) {
                allIncomingRequests = res.data != null ? res.data : Collections.emptyList();
                applyRequestFilter();
            }
        });
    }

    private void applyRequestFilter() {
        java.util.List<FoodRequest> filtered = new java.util.ArrayList<>();
        for (FoodRequest r : allIncomingRequests) {
            if (activeRequestFilterId == R.id.chipReqNgo) {
                if (Constants.ROLE_NGO.equals(r.getRequesterRole())) filtered.add(r);
            } else if (activeRequestFilterId == R.id.chipReqReceiver) {
                if (Constants.ROLE_RECEIVER.equals(r.getRequesterRole())) filtered.add(r);
            } else if (activeRequestFilterId == R.id.chipReqPending) {
                if (Constants.REQ_STATUS_PENDING.equals(r.getStatus())) filtered.add(r);
            } else if (activeRequestFilterId == R.id.chipReqAccepted) {
                String st = r.getStatus();
                if (Constants.REQ_STATUS_ACCEPTED.equals(st)
                        || Constants.REQ_STATUS_PICKUP_SCHEDULED.equals(st)
                        || Constants.REQ_STATUS_PICKED_UP.equals(st)
                        || Constants.REQ_STATUS_HANDED_OVER.equals(st)
                        || Constants.REQ_STATUS_AWAITING_CONFIRMATION.equals(st)) {
                    filtered.add(r);
                }
            } else if (activeRequestFilterId == R.id.chipReqRejected) {
                if (Constants.REQ_STATUS_REJECTED.equals(r.getStatus())
                        || Constants.REQ_STATUS_UNAVAILABLE.equals(r.getStatus())) {
                    filtered.add(r);
                }
            } else if (activeRequestFilterId == R.id.chipReqCancelled) {
                if (Constants.REQ_STATUS_CANCELLED.equals(r.getStatus())) filtered.add(r);
            } else if (activeRequestFilterId == R.id.chipReqCompleted) {
                if (Constants.REQ_STATUS_COMPLETED.equals(r.getStatus())) filtered.add(r);
            } else {
                filtered.add(r);
            }
        }
        requestAdapter.submitList(filtered);
        binding.tvNoRequests.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        binding.recyclerDonationRequests.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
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
                donation.getEffectiveCategory(),
                donation.getFoodType()
        ));

        binding.tvQtySummary.setText(getString(
                R.string.label_qty_breakdown_format,
                donation.getEffectiveTotalQuantity(),
                donation.getEffectiveUnit(),
                donation.getEffectiveReservedQuantity(),
                donation.getEffectiveAvailableQuantity()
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
                && donation.getEffectiveReservedQuantity() == 0
                && (Constants.STATUS_AVAILABLE.equals(donation.getStatus())
                || Constants.STATUS_REQUEST_RECEIVED.equals(donation.getStatus()))
                && !DateUtil.isExpired(donation.getExpiryTime());
        binding.layoutOwnerActions.setVisibility(canModify ? View.VISIBLE : View.GONE);

        if (donation.getAcceptedBy() != null && !donation.getAcceptedBy().isEmpty()) {
            loadNgoContact(donation.getAcceptedBy());
        } else {
            binding.cardNgoDetails.setVisibility(View.GONE);
        }

        if (Constants.STATUS_COMPLETED.equals(donation.getStatus()) && donation.getNgoRating() > 0f) {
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
        } else {
            binding.cardRating.setVisibility(View.GONE);
        }
    }

    private void loadNgoContact(String ngoUid) {
        donorViewModel.getNgoDetails(ngoUid).observe(this, res -> {
            if (res.status == Resource.Status.SUCCESS && res.data != null) {
                User collector = res.data;
                binding.cardNgoDetails.setVisibility(View.VISIBLE);
                String roleLabel = Constants.formatRoleDisplay(collector.getRole(), collector.getDonorType());
                binding.tvCollectorCardTitle.setText("Latest Collector (" + roleLabel + ")");
                binding.tvNgoName.setText(collector.getDisplayIdentity());
                if (Constants.ROLE_RECEIVER.equals(collector.getRole())) {
                    binding.tvNgoReg.setText(R.string.label_receiver_role);
                } else {
                    binding.tvNgoReg.setText(getString(R.string.label_ngo_reg_format,
                            collector.getRegNo() != null && !collector.getRegNo().isEmpty() ? collector.getRegNo() : "-"));
                }
                binding.tvNgoPhone.setText(collector.getPhone());
                binding.tvNgoEmail.setText(collector.getEmail());

                DialogUtil.setSafeOnClickListener(binding.btnCallNgo, v -> {
                    if (collector.getPhone() != null && !collector.getPhone().isEmpty()) {
                        Intent dialIntent = new Intent(Intent.ACTION_DIAL,
                                Uri.parse("tel:" + collector.getPhone()));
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

    private void openLegacyRatingDialog() {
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

    // FoodRequestAdapter callbacks for Donor managing incoming partial/full requests
    @Override
    public void onItemClick(FoodRequest request) {
        if (request.getRequesterId() != null && !request.getRequesterId().isEmpty()) {
            Intent intent = new Intent(this, UserProfileActivity.class);
            intent.putExtra(Constants.EXTRA_USER_ID, request.getRequesterId());
            startActivity(intent);
        }
    }

    @Override
    public void onAccept(FoodRequest request) {
        observeRequestMutation(
                foodRequestViewModel.acceptFoodRequest(request.getId()),
                R.string.msg_request_accepted
        );
    }

    @Override
    public void onReject(FoodRequest request) {
        observeRequestMutation(
                foodRequestViewModel.rejectFoodRequest(request.getId()),
                R.string.msg_request_rejected
        );
    }

    @Override
    public void onSchedulePickup(FoodRequest request) {
        RequestActionHelper.pickPickupSlot(this, (ts, formatted) -> observeRequestMutation(
                foodRequestViewModel.schedulePickup(request.getId(), ts, formatted),
                R.string.msg_pickup_scheduled
        ));
    }

    @Override
    public void onMarkPickedUp(FoodRequest request) {
        observeRequestMutation(
                foodRequestViewModel.markRequestPickedUp(request.getId()),
                R.string.msg_marked_picked_up
        );
    }

    @Override
    public void onMarkHandedOver(FoodRequest request) {
        observeRequestMutation(
                foodRequestViewModel.markHandedOver(request.getId()),
                R.string.msg_marked_handed_over
        );
    }

    @Override
    public void onConfirmReceived(FoodRequest request) {
    }

    @Override
    public void onMarkCompleted(FoodRequest request) {
        observeRequestMutation(
                foodRequestViewModel.markRequestCompleted(request.getId()),
                R.string.msg_request_completed
        );
    }

    @Override
    public void onCancel(FoodRequest request) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_cancel_pickup_title)
                .setMessage(R.string.dialog_cancel_pickup_body)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> observeRequestMutation(
                        foodRequestViewModel.cancelFoodRequest(request.getId()),
                        R.string.msg_request_cancelled
                ))
                .show();
    }

    @Override
    public void onRateCounterpart(FoodRequest request) {
        DonorActionHelper.showRateUserDialog(this, R.string.btn_rate_collector, (rating, comment) ->
                observeRequestMutation(
                        reviewRepository.submitReview(request.getId(), rating, comment),
                        R.string.msg_collector_rated
                ));
    }

    private void observeRequestMutation(LiveData<Resource<String>> liveData, int successMsgRes) {
        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }
        liveData.observe(this, res -> {
            if (res.status == Resource.Status.LOADING) {
                showLoading(true);
            } else if (res.status == Resource.Status.SUCCESS) {
                showLoading(false);
                Toast.makeText(this, successMsgRes, Toast.LENGTH_SHORT).show();
                loadDonationDetails();
            } else if (res.status == Resource.Status.ERROR) {
                showLoading(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        res.message != null ? res.message : getString(R.string.error_generic));
            }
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
