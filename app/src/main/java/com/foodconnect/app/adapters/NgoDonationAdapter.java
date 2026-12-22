package com.foodconnect.app.adapters;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ItemNgoDonationBinding;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.DonationStatusUtil;
import com.foodconnect.app.utils.ExpiryClassifier;
import com.foodconnect.app.utils.MapUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter displaying eligible donations for NGOs and Receivers with remaining
 * available quantity, donor identity/verification badge, urgent expiry highlighting, and distance.
 */
public class NgoDonationAdapter extends RecyclerView.Adapter<NgoDonationAdapter.NgoDonationViewHolder> {

    public interface OnItemClickListener {
        void onDonationClick(Donation donation);
    }

    private final List<Donation> items = new ArrayList<>();
    private final OnItemClickListener listener;
    private double userLat = 0.0;
    private double userLng = 0.0;

    public NgoDonationAdapter(OnItemClickListener listener) {
        this.listener = listener;
    }

    public void setUserLocation(double lat, double lng) {
        this.userLat = lat;
        this.userLng = lng;
        notifyDataSetChanged();
    }

    public void submitList(List<Donation> donations) {
        items.clear();
        if (donations != null) {
            items.addAll(donations);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public NgoDonationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemNgoDonationBinding binding = ItemNgoDonationBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new NgoDonationViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull NgoDonationViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class NgoDonationViewHolder extends RecyclerView.ViewHolder {
        private final ItemNgoDonationBinding binding;

        NgoDonationViewHolder(ItemNgoDonationBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(Donation donation) {
            Context context = binding.getRoot().getContext();

            binding.tvTitle.setText(donation.getTitle());
            int avail = donation.getEffectiveAvailableQuantity();
            int total = donation.getEffectiveTotalQuantity();
            String donorName = donation.getDonorDisplayName() != null && !donation.getDonorDisplayName().isEmpty()
                    ? donation.getDonorDisplayName()
                    : "Donor";
            String badge = donation.getDonorVerifiedBadge() != null && !donation.getDonorVerifiedBadge().isEmpty()
                    ? "  ✓ " + donation.getDonorVerifiedBadge()
                    : "";

            binding.tvFoodMeta.setText(String.format(
                    Locale.getDefault(),
                    "%s • %s • %d/%d %s left",
                    donation.getEffectiveCategory(),
                    donation.getFoodType(),
                    avail,
                    total,
                    donation.getEffectiveUnit()
            ));
            binding.tvAddress.setText(String.format(
                    Locale.getDefault(),
                    "By %s%s • %s",
                    donorName,
                    badge,
                    donation.getAddress()
            ));

            binding.tvStatusBadge.setText(donation.getStatus());
            Drawable bg = binding.tvStatusBadge.getBackground();
            if (bg != null) {
                Drawable wrapped = DrawableCompat.wrap(bg.mutate());
                DrawableCompat.setTint(wrapped, DonationStatusUtil.getStatusColor(context, donation.getStatus()));
                binding.tvStatusBadge.setBackground(wrapped);
            }

            double distKm = MapUtil.calculateDistanceKm(
                    userLat, userLng, donation.getLatitude(), donation.getLongitude());
            String distText = MapUtil.formatDistance(distKm);
            if (distText.isEmpty()) {
                binding.tvDistance.setVisibility(View.GONE);
            } else {
                binding.tvDistance.setVisibility(View.VISIBLE);
                binding.tvDistance.setText(distText);
            }

            long nowMs = System.currentTimeMillis();
            String tier = ExpiryClassifier.classify(donation, nowMs);
            if (Constants.STATUS_COMPLETED.equals(donation.getStatus())
                    || Constants.STATUS_CANCELLED.equals(donation.getStatus())) {
                binding.tvExpiry.setText(DateUtil.formatTimestamp(donation.getCreatedAt()));
            } else if (ExpiryClassifier.TIER_EXPIRED.equals(tier)) {
                binding.tvExpiry.setText(R.string.label_expired_history_only);
            } else {
                String rem = ExpiryClassifier.getRemainingTimeLabel(donation.getExpiryTime(), nowMs);
                if (ExpiryClassifier.TIER_CRITICAL.equals(tier)) {
                    binding.tvExpiry.setText("CRITICAL • " + rem);
                } else if (ExpiryClassifier.TIER_URGENT.equals(tier)) {
                    binding.tvExpiry.setText("URGENT • " + rem);
                } else if (ExpiryClassifier.TIER_EXPIRING_SOON.equals(tier)) {
                    binding.tvExpiry.setText("EXPIRING SOON • " + rem);
                } else {
                    binding.tvExpiry.setText(rem);
                }
            }

            String imageUrl = donation.getImageUrl();
            Glide.with(context)
                    .load(imageUrl != null && !imageUrl.isEmpty() ? imageUrl : null)
                    .placeholder(R.drawable.bg_food_placeholder)
                    .fallback(R.drawable.bg_food_placeholder)
                    .error(R.drawable.bg_food_placeholder)
                    .centerCrop()
                    .into(binding.ivFoodThumb);

            DialogUtil.setSafeOnClickListener(binding.getRoot(), v -> listener.onDonationClick(donation));
        }
    }
}
