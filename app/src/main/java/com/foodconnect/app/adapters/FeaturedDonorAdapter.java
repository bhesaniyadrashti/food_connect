package com.foodconnect.app.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ItemFeaturedDonorBinding;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.DonorLeaderboardUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter displaying ranked Individual and Business Food Donors in the leaderboard.
 */
public class FeaturedDonorAdapter extends RecyclerView.Adapter<FeaturedDonorAdapter.ViewHolder> {

    public interface OnDonorClickListener {
        void onDonorClick(User donor);
    }

    private final List<DonorLeaderboardUtil.RankedDonor> items = new ArrayList<>();
    private final OnDonorClickListener listener;

    public FeaturedDonorAdapter(@NonNull OnDonorClickListener listener) {
        this.listener = listener;
    }

    public void setItems(@NonNull List<DonorLeaderboardUtil.RankedDonor> ranked) {
        items.clear();
        items.addAll(ranked);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemFeaturedDonorBinding binding = ItemFeaturedDonorBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DonorLeaderboardUtil.RankedDonor entry = items.get(position);
        User user = entry.user;
        Context ctx = holder.itemView.getContext();

        holder.binding.tvRank.setText(ctx.getString(R.string.label_rank_format, position + 1));
        holder.binding.tvDonorIdentity.setText(user.getDisplayIdentity());

        StringBuilder sub = new StringBuilder();
        if (user.isBusinessDonor()) {
            sub.append(user.getBusinessType() != null && !user.getBusinessType().isEmpty()
                    ? user.getBusinessType() : "Restaurant / Business");
        } else {
            sub.append("Individual Donor");
        }
        if (user.getCity() != null && !user.getCity().trim().isEmpty()) {
            sub.append(" • ").append(user.getCity().trim());
        } else if (!user.getEffectiveAddress().isEmpty()) {
            sub.append(" • ").append(user.getEffectiveAddress());
        }
        holder.binding.tvDonorSubtitle.setText(sub.toString());

        holder.binding.tvDonorMetrics.setText(ctx.getString(
                R.string.label_leaderboard_stats_format,
                entry.displayCompletedCount,
                entry.displayQuantity,
                user.getAverageRating()));

        holder.binding.chipFeatured.setVisibility(user.isFeatured() ? View.VISIBLE : View.GONE);
        if (user.getVerificationBadge() != null && !user.getVerificationBadge().isEmpty()) {
            holder.binding.chipVerified.setText(user.getVerificationBadge());
            holder.binding.chipVerified.setVisibility(View.VISIBLE);
        } else {
            holder.binding.chipVerified.setVisibility(View.GONE);
        }

        String avatar = user.getEffectiveAvatarUrl();
        if (avatar != null && !avatar.isEmpty()) {
            Glide.with(ctx)
                    .load(avatar)
                    .placeholder(R.drawable.ic_default_avatar)
                    .error(R.drawable.ic_default_avatar)
                    .circleCrop()
                    .into(holder.binding.ivDonorAvatar);
        } else {
            holder.binding.ivDonorAvatar.setImageResource(R.drawable.ic_default_avatar);
        }

        holder.itemView.setOnClickListener(v -> listener.onDonorClick(user));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemFeaturedDonorBinding binding;

        ViewHolder(ItemFeaturedDonorBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
