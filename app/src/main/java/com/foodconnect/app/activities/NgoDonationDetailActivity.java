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

import com.bumptech.glide.Glide;
import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ActivityNgoDonationDetailBinding;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.User;
import com.foodconnect.app.repositories.NgoRepository;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.DonationStatusUtil;
import com.foodconnect.app.utils.MapUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.Resource;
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

import java.util.Locale;

/**
 * Donation detail screen for NGOs featuring photo, map preview, donor contact,
 * atomic Accept Donation transaction, status progression, and Google Maps navigation.
 */
public class NgoDonationDetailActivity extends AppCompatActivity implements OnMapReadyCallback {

    private ActivityNgoDonationDetailBinding binding;
    private NgoViewModel ngoViewModel;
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
        loadingDialog = DialogUtil.createLoadingDialog(this, getString(R.string.loading_please_wait));
        binding.toolbar.setNavigationOnClickListener(v -> finish());

        SupportMapFragment mapFragment = (SupportMapFragment)
                getSupportFragmentManager().findFragmentById(R.id.detailMapFragment);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        setupButtonListeners();
        loadDonationDetails();
    }

    private void setupButtonListeners() {
        DialogUtil.setSafeOnClickListener(binding.btnNavigate, v -> {
            if (currentDonation != null) {
                MapUtil.openGoogleMapsNavigation(
                        this, currentDonation.getLatitude(), currentDonation.getLongitude());
            }
        });

        DialogUtil.setSafeOnClickListener(binding.btnAcceptDonation, v -> confirmAcceptDonation());
        DialogUtil.setSafeOnClickListener(binding.btnMarkPickedUp, v ->
                transitionStatus(Constants.STATUS_ACCEPTED, Constants.STATUS_PICKED_UP, R.string.msg_marked_picked_up));
        DialogUtil.setSafeOnClickListener(binding.btnMarkCompleted, v ->
                transitionStatus(Constants.STATUS_PICKED_UP, Constants.STATUS_COMPLETED, R.string.msg_marked_completed));
        DialogUtil.setSafeOnClickListener(binding.btnCancelPickup, v -> confirmCancelPickup());
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        this.googleMap = map;
        googleMap.getUiSettings().setScrollGesturesEnabled(false);
        googleMap.getUiSettings().setZoomControlsEnabled(true);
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
        updateActionButtons(donation);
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
                binding.tvDonorName.setText(donor.getName());
                binding.tvDonorPhone.setText(donor.getPhone());
                DialogUtil.setSafeOnClickListener(binding.btnCallDonor, v -> {
                    if (donor.getPhone() != null && !donor.getPhone().isEmpty()) {
                        startActivity(new Intent(Intent.ACTION_DIAL,
                                Uri.parse("tel:" + donor.getPhone())));
                    }
                });
            }
        });
    }

    private void updateActionButtons(Donation donation) {
        binding.btnAcceptDonation.setVisibility(View.GONE);
        binding.btnMarkPickedUp.setVisibility(View.GONE);
        binding.btnMarkCompleted.setVisibility(View.GONE);
        binding.btnCancelPickup.setVisibility(View.GONE);

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String uid = currentUser != null ? currentUser.getUid() : "";
        String status = donation.getStatus();

        if (Constants.STATUS_AVAILABLE.equals(status) && !DateUtil.isExpired(donation.getExpiryTime())) {
            binding.btnAcceptDonation.setVisibility(View.VISIBLE);
        } else if (uid.equals(donation.getAcceptedBy())) {
            if (Constants.STATUS_ACCEPTED.equals(status)) {
                binding.btnMarkPickedUp.setVisibility(View.VISIBLE);
                binding.btnCancelPickup.setVisibility(View.VISIBLE);
            } else if (Constants.STATUS_PICKED_UP.equals(status)) {
                binding.btnMarkCompleted.setVisibility(View.VISIBLE);
            }
        }
    }

    private void confirmAcceptDonation() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_accept_title)
                .setMessage(R.string.dialog_accept_body)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.btn_accept_donation, (d, w) -> performAccept())
                .show();
    }

    private void performAccept() {
        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }
        ngoViewModel.acceptDonation(donationId).observe(this, res -> {
            if (res.status == Resource.Status.LOADING) {
                showLoading(true, getString(R.string.loading_updating_status));
            } else if (res.status == Resource.Status.SUCCESS) {
                showLoading(false, null);
                Toast.makeText(this, R.string.msg_donation_accepted, Toast.LENGTH_LONG).show();
                loadDonationDetails();
            } else if (res.status == Resource.Status.ERROR) {
                showLoading(false, null);
                String msg = res.message;
                if (NgoRepository.ERR_ALREADY_ACCEPTED.equals(msg)) {
                    msg = getString(R.string.error_already_accepted);
                } else if (NgoRepository.ERR_DONATION_EXPIRED.equals(msg)) {
                    msg = getString(R.string.error_donation_expired);
                } else if (msg == null) {
                    msg = getString(R.string.error_generic);
                }
                DialogUtil.showErrorSnackbar(binding.getRoot(), msg);
                loadDonationDetails();
            }
        });
    }

    private void confirmCancelPickup() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_cancel_pickup_title)
                .setMessage(R.string.dialog_cancel_pickup_body)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) ->
                        transitionStatus(Constants.STATUS_ACCEPTED, Constants.STATUS_CANCELLED, R.string.msg_pickup_cancelled))
                .show();
    }

    private void transitionStatus(String expectedCurrent, String newStatus, int successMsgRes) {
        if (!NetworkUtil.isNetworkAvailable(this)) {
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }
        ngoViewModel.updatePickupStatus(donationId, expectedCurrent, newStatus).observe(this, res -> {
            if (res.status == Resource.Status.LOADING) {
                showLoading(true, getString(R.string.loading_updating_status));
            } else if (res.status == Resource.Status.SUCCESS) {
                showLoading(false, null);
                Toast.makeText(this, successMsgRes, Toast.LENGTH_LONG).show();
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
