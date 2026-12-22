package com.foodconnect.app.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ItemReviewBinding;
import com.foodconnect.app.models.Review;
import com.foodconnect.app.utils.DateUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter displaying user ratings and written reviews.
 */
public class ReviewAdapter extends RecyclerView.Adapter<ReviewAdapter.ViewHolder> {

    private final List<Review> items = new ArrayList<>();

    public void setItems(@NonNull List<Review> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemReviewBinding binding = ItemReviewBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Review review = items.get(position);
        Context ctx = holder.itemView.getContext();

        String name = review.getReviewerName() != null ? review.getReviewerName()
                : ctx.getString(R.string.label_unknown_user);
        String role = review.getReviewerRole() != null ? review.getReviewerRole() : "";
        holder.binding.tvReviewerName.setText(role.isEmpty()
                ? name
                : ctx.getString(R.string.label_reviewer_role_format, name, role));

        holder.binding.tvReviewRating.setText(
                String.format(Locale.getDefault(), "★ %.1f", review.getRating()));

        if (review.getCreatedAt() != null) {
            holder.binding.tvReviewDate.setText(DateUtil.getRelativeTimeAgo(review.getCreatedAt()));
            holder.binding.tvReviewDate.setVisibility(View.VISIBLE);
        } else {
            holder.binding.tvReviewDate.setVisibility(View.GONE);
        }

        if (review.getComment() != null && !review.getComment().trim().isEmpty()) {
            holder.binding.tvReviewComment.setText(review.getComment().trim());
            holder.binding.tvReviewComment.setVisibility(View.VISIBLE);
        } else {
            holder.binding.tvReviewComment.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemReviewBinding binding;

        ViewHolder(ItemReviewBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
