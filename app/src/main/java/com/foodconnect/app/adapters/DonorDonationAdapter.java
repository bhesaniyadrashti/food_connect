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
import com.foodconnect.app.databinding.ItemDonorDonationBinding;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.DonationStatusUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter displaying a Donor's food donations with full quantity breakdown,
 * request count, expiry countdown, urgent highlighting, and contextual actions.
 */
public class DonorDonationAdapter extends RecyclerView.Adapter<DonorDonationAdapter.DonationViewHolder> {

    public interface OnDonationActionListener {
        void onItemClick(Donation donation);
        void onEditClick(Donation donation);
        void onDeleteClick(Donation donation);
        void onRateNgoClick(Donation donation);
    }

    private final List<Donation> donations = new ArrayList<>();
    private final OnDonationActionListener listener;

    public DonorDonationAdapter(OnDonationActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<Donation> newList) {
        donations.clear();
        if (newList != null) {
            donations.addAll(newList);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public DonationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemDonorDonationBinding binding = ItemDonorDonationBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new DonationViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull DonationViewHolder holder, int position) {
        holder.bind(donations.get(position));
    }

    @Override
    public int getItemCount() {
        return donations.size();
    }

    class DonationViewHolder extends RecyclerView.ViewHolder {
        private final ItemDonorDonationBinding binding;

        DonationViewHolder(ItemDonorDonationBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(Donation donation) {
            Context context = binding.getRoot().getContext();

            binding.tvTitle.setText(donation.getTitle());
            binding.tvFoodMeta.setText(String.format(
                    Locale.getDefault(),
                    "%s  •  %s",
                    donation.getEffectiveCategory(),
                    donation.getFoodType()
            ));

            int total = donation.getEffectiveTotalQuantity();
            int reserved = donation.getEffectiveReservedQuantity();
            int available = donation.getEffectiveAvailableQuantity();
            int completed = donation.getCompletedQuantity();
            String unit = donation.getEffectiveUnit();
            if (Constants.STATUS_COMPLETED.equals(donation.getStatus()) || completed > 0) {
                binding.tvQuantityBreakdown.setText(String.format(
                        Locale.getDefault(),
                        "Distributed: %d / %d %s  •  Reserved: %d  •  Left: %d",
                        completed, total, unit, reserved, available
                ));
            } else {
                binding.tvQuantityBreakdown.setText(context.getString(
                        R.string.label_qty_breakdown_format,
                        total,
                        unit,
                        reserved,
                        available
                ));
            }

            binding.tvAddress.setText(donation.getAddress());
            binding.tvDonationDate.setText(context.getString(
                    R.string.label_donation_date_format,
                    DateUtil.formatTimestamp(donation.getCreatedAt())
            ));

            String expiryText = Constants.STATUS_COMPLETED.equals(donation.getStatus())
                    ? context.getString(R.string.label_packed_format, DateUtil.formatTimestamp(donation.getPackedTime()))
                    : context.getString(R.string.label_expiry_format, DateUtil.formatTimestamp(donation.getExpiryTime()));
            binding.tvExpiry.setText(expiryText);

            boolean isUrgent = !Constants.STATUS_COMPLETED.equals(donation.getStatus())
                    && !Constants.STATUS_CANCELLED.equals(donation.getStatus())
                    && !Constants.STATUS_EXPIRED.equals(donation.getStatus())
                    && available > 0
                    && DateUtil.isExpiringSoon(donation.getExpiryTime());
            binding.tvUrgentBadge.setVisibility(isUrgent ? View.VISIBLE : View.GONE);

            int reqCount = donation.getRequestCount();
            int pendingCount = donation.getPendingRequestCount();
            if (pendingCount > 0) {
                binding.tvRequestCount.setText(context.getString(
                        R.string.label_requests_pending_format, reqCount, pendingCount));
            } else {
                binding.tvRequestCount.setText(context.getString(
                        R.string.label_requests_received_format, reqCount));
            }

            // Status Badge
            binding.tvStatusBadge.setText(donation.getStatus());
            Drawable bg = binding.tvStatusBadge.getBackground();
            if (bg != null) {
                Drawable wrapped = DrawableCompat.wrap(bg.mutate());
                DrawableCompat.setTint(wrapped, DonationStatusUtil.getStatusColor(context, donation.getStatus()));
                binding.tvStatusBadge.setBackground(wrapped);
            }

            String imageUrl = donation.getImageUrl();
            Glide.with(context)
                    .load(imageUrl != null && !imageUrl.isEmpty() ? imageUrl : null)
                    .placeholder(R.drawable.bg_food_placeholder)
                    .fallback(R.drawable.bg_food_placeholder)
                    .error(R.drawable.bg_food_placeholder)
                    .centerCrop()
                    .into(binding.ivFoodThumb);

            // Action footer visibility
            boolean canModify = reserved == 0
                    && (Constants.STATUS_AVAILABLE.equals(donation.getStatus())
                    || Constants.STATUS_REQUEST_RECEIVED.equals(donation.getStatus()))
                    && !DateUtil.isExpired(donation.getExpiryTime());
            boolean isCompleted = Constants.STATUS_COMPLETED.equals(donation.getStatus());

            if (canModify) {
                binding.layoutActions.setVisibility(View.VISIBLE);
                binding.btnEdit.setVisibility(View.VISIBLE);
                binding.btnDelete.setVisibility(View.VISIBLE);
                binding.btnRateNgo.setVisibility(View.GONE);
                binding.tvRatingSummary.setVisibility(View.GONE);
            } else if (isCompleted && donation.getNgoRating() > 0f) {
                binding.layoutActions.setVisibility(View.VISIBLE);
                binding.btnEdit.setVisibility(View.GONE);
                binding.btnDelete.setVisibility(View.GONE);
                binding.btnRateNgo.setVisibility(View.GONE);
                binding.tvRatingSummary.setVisibility(View.VISIBLE);
                binding.tvRatingSummary.setText(String.format(
                        Locale.getDefault(), "★ %.1f / 5", donation.getNgoRating()));
            } else {
                binding.layoutActions.setVisibility(View.GONE);
            }

            DialogUtil.setSafeOnClickListener(binding.getRoot(), v -> listener.onItemClick(donation));
            DialogUtil.setSafeOnClickListener(binding.btnEdit, v -> listener.onEditClick(donation));
            DialogUtil.setSafeOnClickListener(binding.btnDelete, v -> listener.onDeleteClick(donation));
            DialogUtil.setSafeOnClickListener(binding.btnRateNgo, v -> listener.onRateNgoClick(donation));
        }
    }
}
