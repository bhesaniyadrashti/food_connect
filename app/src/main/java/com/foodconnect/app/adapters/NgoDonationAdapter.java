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
import com.foodconnect.app.utils.MapUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter displaying donations for NGOs along with calculated distance and expiry countdown.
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
            binding.tvFoodMeta.setText(String.format(
                    Locale.getDefault(),
                    "%s  •  %s",
                    donation.getFoodType(),
                    context.getString(R.string.label_serves_format, donation.getQuantity())
            ));
            binding.tvAddress.setText(donation.getAddress());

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

            if (Constants.STATUS_COMPLETED.equals(donation.getStatus())
                    || Constants.STATUS_CANCELLED.equals(donation.getStatus())
                    || Constants.STATUS_EXPIRED.equals(donation.getStatus())) {
                binding.tvExpiry.setText(DateUtil.formatTimestamp(donation.getCreatedAt()));
            } else {
                binding.tvExpiry.setText(DateUtil.getRemainingTimeLabel(donation.getExpiryTime()));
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
