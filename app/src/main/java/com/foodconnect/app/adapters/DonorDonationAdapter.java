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
 * RecyclerView adapter displaying a Donor's food donations with status-specific actions.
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
                    donation.getFoodType(),
                    context.getString(R.string.label_serves_format, donation.getQuantity())
            ));
            binding.tvAddress.setText(donation.getAddress());

            String expiryText = Constants.STATUS_COMPLETED.equals(donation.getStatus())
                    ? context.getString(R.string.label_packed_format, DateUtil.formatTimestamp(donation.getPackedTime()))
                    : context.getString(R.string.label_expiry_format, DateUtil.formatTimestamp(donation.getExpiryTime()));
            binding.tvExpiry.setText(expiryText);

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
            boolean isAvailable = Constants.STATUS_AVAILABLE.equals(donation.getStatus())
                    && !DateUtil.isExpired(donation.getExpiryTime());
            boolean isCompleted = Constants.STATUS_COMPLETED.equals(donation.getStatus());

            if (isAvailable) {
                binding.layoutActions.setVisibility(View.VISIBLE);
                binding.btnEdit.setVisibility(View.VISIBLE);
                binding.btnDelete.setVisibility(View.VISIBLE);
                binding.btnRateNgo.setVisibility(View.GONE);
                binding.tvRatingSummary.setVisibility(View.GONE);
            } else if (isCompleted) {
                binding.layoutActions.setVisibility(View.VISIBLE);
                binding.btnEdit.setVisibility(View.GONE);
                binding.btnDelete.setVisibility(View.GONE);
                if (donation.getNgoRating() > 0f) {
                    binding.btnRateNgo.setVisibility(View.GONE);
                    binding.tvRatingSummary.setVisibility(View.VISIBLE);
                    binding.tvRatingSummary.setText(String.format(
                            Locale.getDefault(), "★ %.1f / 5", donation.getNgoRating()));
                } else {
                    binding.btnRateNgo.setVisibility(View.VISIBLE);
                    binding.tvRatingSummary.setVisibility(View.GONE);
                }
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
