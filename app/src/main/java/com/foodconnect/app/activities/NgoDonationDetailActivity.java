package com.foodconnect.app.activities;

import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.foodconnect.app.R;
import com.foodconnect.app.adapters.FoodRequestAdapter;
import com.foodconnect.app.databinding.ActivityNgoDonationDetailBinding;
import com.foodconnect.app.databinding.DialogRequestFoodBinding;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.User;
import com.foodconnect.app.repositories.ReviewRepository;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.DonationStatusUtil;
import com.foodconnect.app.utils.DonorActionHelper;
import com.foodconnect.app.utils.MapUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.RequestActionHelper;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.viewmodels.FoodRequestViewModel;
import com.foodconnect.app.viewmodels.NgoViewModel;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Donation detail screen for NGOs and Receivers featuring photo, map preview, donor identity/contact,
 * remaining quantity breakdown, Request Food (All / Specific Quantity), and request status tracking.
 */
public class NgoDonationDetailActivity extends AppCompatActivity
        implements OnMapReadyCallback, FoodRequestAdapter.OnRequestActionListener {

    private ActivityNgoDonationDetailBinding binding;
    private NgoViewModel ngoViewModel;
    private FoodRequestViewModel foodRequestViewModel;
    private ReviewRepository reviewRepository;
    private FoodRequestAdapter myRequestsAdapter;
    private AlertDialog loadingDialog;
    private GoogleMap googleMap;

    private String donationId;
    private double ngoLat = 0.0;
    private double ngoLng = 0.0;
    private Donation currentDonation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityNgoDonationDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        donationId = getIntent().getStringExtra(Constants.EXTRA_DONATION_ID);
        ngoLat = getIntent().getDoubleExtra(Constants.EXTRA_LATITUDE, 0.0);
        ngoLng = getIntent().getDoubleExtra(Constants.EXTRA_LONGITUDE, 0.0);
        if (donationId == null || donationId.isEmpty()) {
            finish();
            return;
        }

        ngoViewModel = new ViewModelProvider(this).get(NgoViewModel.class);
        foodRequestViewModel = new ViewModelProvider(this).get(FoodRequestViewModel.class);
        reviewRepository = new ReviewRepository();
        loadingDialog = DialogUtil.createLoadingDialog(this, getString(R.string.loading_please_wait));
        binding.toolbar.setNavigationOnClickListener(v -> finish());

        myRequestsAdapter = new FoodRequestAdapter(false, this);
        binding.recyclerMyDonationRequests.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerMyDonationRequests.setAdapter(myRequestsAdapter);

        SupportMapFragment mapFragment = (SupportMapFragment)
                getSupportFragmentManager().findFragmentById(R.id.detailMapFragment);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        setupButtonListeners();
        loadDonationDetails();
        observeMyRequestsForDonation();
    }

    private void setupButtonListeners() {
        DialogUtil.setSafeOnClickListener(binding.btnNavigate, v -> {
            if (currentDonation != null) {
                MapUtil.openGoogleMapsNavigation(
                        this, currentDonation.getLatitude(), currentDonation.getLongitude());
            }
        });

        DialogUtil.setSafeOnClickListener(binding.btnRequestFood, v -> showRequestFoodDialog());
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        this.googleMap = map;
        googleMap.getUiSettings().setScrollGesturesEnabled(false);
        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(
                MapUtil.getIndiaCenter(), MapUtil.INDIA_OVERVIEW_ZOOM));
        renderDonationMarker();
    }

    private void loadDonationDetails() {
        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }

        ngoViewModel.getDonationById(donationId).observe(this, res -> {
            if (res.status == Resource.Status.LOADING) {
                showLoading(true, getString(R.string.loading_please_wait));
            } else if (res.status == Resource.Status.SUCCESS && res.data != null) {
                showLoading(false, null);
                bindDonation(res.data);
            } else if (res.status == Resource.Status.ERROR) {
                showLoading(false, null);
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        res.message != null ? res.message : getString(R.string.error_generic));
            }
        });
    }

    private void observeMyRequestsForDonation() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String uid = currentUser != null ? currentUser.getUid() : "";
        foodRequestViewModel.getRequestsForDonation(donationId).observe(this, res -> {
            if (res.status == Resource.Status.SUCCESS && res.data != null) {
                List<FoodRequest> mine = new ArrayList<>();
                for (FoodRequest r : res.data) {
                    if (uid.equals(r.getRequesterId())) {
                        mine.add(r);
                    }
                }
                myRequestsAdapter.submitList(mine);
                binding.recyclerMyDonationRequests.setVisibility(mine.isEmpty() ? View.GONE : View.VISIBLE);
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

        int available = donation.getEffectiveAvailableQuantity();
        int total = donation.getEffectiveTotalQuantity();
        binding.tvAvailableQty.setText(getString(
                R.string.label_available_qty_format,
                available,
                total,
                donation.getEffectiveUnit()
        ));

        boolean urgent = available > 0
                && !DateUtil.isExpired(donation.getExpiryTime())
                && DateUtil.isExpiringSoon(donation.getExpiryTime());
        binding.tvUrgentBanner.setVisibility(urgent ? View.VISIBLE : View.GONE);

        double distKm = MapUtil.calculateDistanceKm(
                ngoLat, ngoLng, donation.getLatitude(), donation.getLongitude());
        String distText = MapUtil.formatDistance(distKm);
        if (distText.isEmpty()) {
            binding.tvDistance.setVisibility(View.GONE);
        } else {
            binding.tvDistance.setVisibility(View.VISIBLE);
            binding.tvDistance.setText(distText);
        }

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

        renderDonationMarker();
        loadDonorContact(donation.getDonorId());
        updateRequestButton(donation);
    }

    private void renderDonationMarker() {
        if (googleMap == null || currentDonation == null) {
            return;
        }
        if (currentDonation.getLatitude() == 0.0 && currentDonation.getLongitude() == 0.0) {
            return;
        }
        googleMap.clear();
        LatLng pos = new LatLng(currentDonation.getLatitude(), currentDonation.getLongitude());
        BitmapDescriptor icon = MapUtil.bitmapDescriptorFromVector(
                this,
                Constants.FOOD_TYPE_NON_VEG.equals(currentDonation.getFoodType())
                        ? R.drawable.ic_marker_non_veg
                        : R.drawable.ic_marker_veg
        );
        googleMap.addMarker(new MarkerOptions()
                .position(pos)
                .title(currentDonation.getTitle())
                .icon(icon));
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(pos, 15f));
    }

    private void loadDonorContact(String donorId) {
        if (donorId == null || donorId.isEmpty()) {
            return;
        }
        ngoViewModel.getDonorDetails(donorId).observe(this, res -> {
            if (res.status == Resource.Status.SUCCESS && res.data != null) {
                User donor = res.data;
                binding.cardDonorDetails.setVisibility(View.VISIBLE);
                String badge = donor.getVerificationBadge() != null && !donor.getVerificationBadge().isEmpty()
                        ? "  ✓ " + donor.getVerificationBadge()
                        : "";
                binding.tvDonorName.setText(donor.getDisplayIdentity() + badge);
                binding.tvDonorPhone.setText(String.format(
                        Locale.getDefault(),
                        "%s  •  ★ %.1f (%d)",
                        donor.getPhone(),
                        donor.getAverageRating(),
                        donor.getTotalReviews()
                ));
                DialogUtil.setSafeOnClickListener(binding.btnCallDonor, v -> {
                    if (donor.getPhone() != null && !donor.getPhone().isEmpty()) {
                        startActivity(new Intent(Intent.ACTION_DIAL,
                                Uri.parse("tel:" + donor.getPhone())));
                    }
                });
                DialogUtil.setSafeOnClickListener(binding.cardDonorDetails, v -> {
                    Intent profileIntent = new Intent(this, UserProfileActivity.class);
                    profileIntent.putExtra(Constants.EXTRA_USER_ID, donor.getUid());
                    startActivity(profileIntent);
                });
            }
        });
    }

    private void updateRequestButton(Donation donation) {
        String st = donation.getStatus();
        boolean expired = DateUtil.isExpired(donation.getExpiryTime()) || Constants.STATUS_EXPIRED.equals(st);
        boolean terminal = Constants.STATUS_COMPLETED.equals(st) || Constants.STATUS_CANCELLED.equals(st);
        int available = donation.getEffectiveAvailableQuantity();

        binding.btnRequestFood.setVisibility(View.VISIBLE);
        if (expired) {
            binding.btnRequestFood.setEnabled(false);
            binding.btnRequestFood.setText(R.string.error_donation_expired);
        } else if (terminal) {
            binding.btnRequestFood.setVisibility(View.GONE);
        } else if (available <= 0 || Constants.STATUS_FULLY_RESERVED.equals(st)) {
            binding.btnRequestFood.setEnabled(false);
            binding.btnRequestFood.setText(R.string.label_fully_reserved);
        } else {
            binding.btnRequestFood.setEnabled(true);
            binding.btnRequestFood.setText(R.string.btn_request_food);
        }
    }

    private void showRequestFoodDialog() {
        if (currentDonation == null) {
            return;
        }
        int available = currentDonation.getEffectiveAvailableQuantity();
        String unit = currentDonation.getEffectiveUnit();
        if (available <= 0 || DateUtil.isExpired(currentDonation.getExpiryTime())) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_donation_expired));
            loadDonationDetails();
            return;
        }

        DialogRequestFoodBinding dlg = DialogRequestFoodBinding.inflate(getLayoutInflater());
        dlg.rbRequestAll.setText(getString(R.string.option_request_all, available, unit));
        dlg.tilRequestedQty.setHint(getString(R.string.hint_requested_quantity, unit));
        DialogUtil.clearErrorOnType(dlg.tilRequestedQty, dlg.etRequestedQty);

        dlg.rgRequestMode.setOnCheckedChangeListener((group, checkedId) -> {
            boolean specific = checkedId == R.id.rbRequestSpecific;
            dlg.tilRequestedQty.setVisibility(specific ? View.VISIBLE : View.GONE);
            if (!specific) {
                dlg.tilRequestedQty.setError(null);
            }
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.title_request_food)
                .setView(dlg.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.btn_submit, null)
                .create();

        dialog.setOnShowListener(d ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                    int qty;
                    if (dlg.rbRequestAll.isChecked()) {
                        qty = available;
                    } else {
                        String raw = dlg.etRequestedQty.getText() == null
                                ? "" : dlg.etRequestedQty.getText().toString().trim();
                        try {
                            qty = Integer.parseInt(raw);
                        } catch (NumberFormatException e) {
                            qty = -1;
                        }
                        if (qty < 1 || qty > available) {
                            dlg.tilRequestedQty.setError(
                                    getString(R.string.error_requested_qty_range, available, unit));
                            return;
                        }
                    }

                    String msg = dlg.etRequestMessage.getText() == null
                            ? "" : dlg.etRequestMessage.getText().toString().trim();

                    if (!NetworkUtil.isNetworkAvailable(this)) {
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                        return;
                    }

                    dialog.dismiss();
                    submitRequest(qty, msg);
                })
        );
        dialog.show();
    }

    private void submitRequest(int requestedQty, String message) {
        foodRequestViewModel.submitFoodRequest(donationId, requestedQty, message)
                .observe(this, res -> {
                    if (res.status == Resource.Status.LOADING) {
                        showLoading(true, getString(R.string.loading_updating_status));
                    } else if (res.status == Resource.Status.SUCCESS) {
                        showLoading(false, null);
                        Toast.makeText(this, R.string.msg_request_submitted, Toast.LENGTH_LONG).show();
                        loadDonationDetails();
                    } else if (res.status == Resource.Status.ERROR) {
                        showLoading(false, null);
                        DialogUtil.showErrorSnackbar(binding.getRoot(),
                                res.message != null ? res.message : getString(R.string.error_generic));
                        loadDonationDetails();
                    }
                });
    }

    // FoodRequestAdapter callbacks for collector's own requests on this donation
    @Override
    public void onItemClick(FoodRequest request) {
    }

    @Override
    public void onAccept(FoodRequest request) {
    }

    @Override
    public void onReject(FoodRequest request) {
    }

    @Override
    public void onSchedulePickup(FoodRequest request) {
        RequestActionHelper.pickPickupSlot(this, (ts, formatted) -> {
            if (!NetworkUtil.isNetworkAvailable(this)) {
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            observeMutation(
                    foodRequestViewModel.schedulePickup(request.getId(), ts, formatted),
                    R.string.msg_pickup_scheduled
            );
        });
    }

    @Override
    public void onMarkPickedUp(FoodRequest request) {
        observeMutation(
                foodRequestViewModel.markRequestPickedUp(request.getId()),
                R.string.msg_marked_picked_up
        );
    }

    @Override
    public void onMarkHandedOver(FoodRequest request) {
    }

    @Override
    public void onConfirmReceived(FoodRequest request) {
        String unit = request.getUnit() != null && !request.getUnit().isEmpty() ? request.getUnit() : "Meals";
        int accepted = request.getEffectiveAcceptedQuantity();
        RequestActionHelper.showConfirmReceiptDialog(this, accepted, unit, actualQty -> observeMutation(
                foodRequestViewModel.confirmReceipt(request.getId(), actualQty),
                R.string.msg_receipt_confirmed
        ));
    }

    @Override
    public void onMarkCompleted(FoodRequest request) {
        onConfirmReceived(request);
    }

    @Override
    public void onCancel(FoodRequest request) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_cancel_pickup_title)
                .setMessage(R.string.dialog_cancel_pickup_body)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> observeMutation(
                        foodRequestViewModel.cancelFoodRequest(request.getId()),
                        R.string.msg_request_cancelled
                ))
                .show();
    }

    @Override
    public void onRateCounterpart(FoodRequest request) {
        DonorActionHelper.showRateUserDialog(this, R.string.btn_rate_donor, (rating, comment) -> {
            if (!NetworkUtil.isNetworkAvailable(this)) {
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            observeMutation(
                    reviewRepository.submitReview(request.getId(), rating, comment),
                    R.string.msg_donor_rated
            );
        });
    }

    private void observeMutation(androidx.lifecycle.LiveData<Resource<String>> liveData, int successResId) {
        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }
        liveData.observe(this, res -> {
            if (res.status == Resource.Status.LOADING) {
                showLoading(true, getString(R.string.loading_updating_status));
            } else if (res.status == Resource.Status.SUCCESS) {
                showLoading(false, null);
                Toast.makeText(this, successResId, Toast.LENGTH_SHORT).show();
                loadDonationDetails();
            } else if (res.status == Resource.Status.ERROR) {
                showLoading(false, null);
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        res.message != null ? res.message : getString(R.string.error_generic));
            }
        });
    }

    private void showLoading(boolean show, String message) {
        if (loadingDialog == null) {
            return;
        }
        if (show && !loadingDialog.isShowing() && !isFinishing()) {
            if (message != null) {
                android.widget.TextView tv = loadingDialog.findViewById(R.id.tvLoadingMessage);
                if (tv != null) {
                    tv.setText(message);
                }
            }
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
