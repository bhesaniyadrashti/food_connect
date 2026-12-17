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
import com.foodconnect.app.databinding.ItemAdminDonationBinding;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.DonationStatusUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Adapter displaying all donations across the platform for Admin oversight and moderation.
 */
public class AdminDonationAdapter extends RecyclerView.Adapter<AdminDonationAdapter.DonationViewHolder> {

    public interface OnDonationAdminActionListener {
        void onOpenDetail(Donation donation);
        void onCancelDonation(Donation donation);
        void onDeleteDonation(Donation donation);
    }

    private final List<Donation> items = new ArrayList<>();
    private final Map<String, User> userMap = new HashMap<>();
    private final OnDonationAdminActionListener listener;

    public AdminDonationAdapter(OnDonationAdminActionListener listener) {
        this.listener = listener;
    }

    public void setUserMap(Map<String, User> map) {
        userMap.clear();
        if (map != null) {
            userMap.putAll(map);
        }
        notifyDataSetChanged();
    }

    public void submitList(List<Donation> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public DonationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemAdminDonationBinding binding = ItemAdminDonationBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new DonationViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull DonationViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class DonationViewHolder extends RecyclerView.ViewHolder {
        private final ItemAdminDonationBinding binding;

        DonationViewHolder(ItemAdminDonationBinding binding) {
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

            User donor = donation.getDonorId() != null ? userMap.get(donation.getDonorId()) : null;
            String donorName = donor != null && donor.getName() != null
                    ? donor.getName() : context.getString(R.string.label_unknown_user);
            binding.tvDonorName.setText(context.getString(R.string.label_donor_format, donorName));
            binding.tvAddress.setText(donation.getAddress());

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

            String status = donation.getStatus();
            boolean canCancel = Constants.STATUS_AVAILABLE.equals(status)
                    || Constants.STATUS_ACCEPTED.equals(status)
                    || Constants.STATUS_PICKED_UP.equals(status);
            binding.btnCancelDonation.setVisibility(canCancel ? View.VISIBLE : View.GONE);

            DialogUtil.setSafeOnClickListener(binding.getRoot(), v -> listener.onOpenDetail(donation));
            DialogUtil.setSafeOnClickListener(binding.btnCancelDonation, v -> listener.onCancelDonation(donation));
            DialogUtil.setSafeOnClickListener(binding.btnDeleteDonation, v -> listener.onDeleteDonation(donation));
        }
    }
}
