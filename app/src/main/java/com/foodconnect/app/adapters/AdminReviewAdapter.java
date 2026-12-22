package com.foodconnect.app.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ItemAdminReviewBinding;
import com.foodconnect.app.models.Review;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.DialogUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Adapter displaying ratings & reviews for Admin moderation.
 */
public class AdminReviewAdapter extends RecyclerView.Adapter<AdminReviewAdapter.ViewHolder> {

    public interface OnDeleteReviewListener {
        void onDeleteReview(Review review);
    }

    private final List<Review> items = new ArrayList<>();
    private final OnDeleteReviewListener listener;

    public AdminReviewAdapter(@NonNull OnDeleteReviewListener listener) {
        this.listener = listener;
    }

    public void setItems(@NonNull List<Review> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemAdminReviewBinding binding = ItemAdminReviewBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Review r = items.get(position);
        Context ctx = holder.itemView.getContext();
        String from = r.getReviewerName() != null ? r.getReviewerName() : ctx.getString(R.string.label_unknown_user);
        String to = r.getTargetName() != null ? r.getTargetName() : ctx.getString(R.string.label_unknown_user);
        holder.binding.tvReviewPair.setText(from + " → " + to);
        holder.binding.tvReviewRating.setText(String.format(Locale.getDefault(), "★ %.1f", r.getRating()));

        if (r.getCreatedAt() != null) {
            holder.binding.tvReviewDate.setText(DateUtil.getRelativeTimeAgo(r.getCreatedAt()));
            holder.binding.tvReviewDate.setVisibility(View.VISIBLE);
        } else {
            holder.binding.tvReviewDate.setVisibility(View.GONE);
        }

        if (r.getComment() != null && !r.getComment().trim().isEmpty()) {
            holder.binding.tvReviewComment.setText(r.getComment().trim());
            holder.binding.tvReviewComment.setVisibility(View.VISIBLE);
        } else {
            holder.binding.tvReviewComment.setVisibility(View.GONE);
        }

        DialogUtil.setSafeOnClickListener(holder.binding.btnDeleteReview, v -> listener.onDeleteReview(r));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemAdminReviewBinding binding;

        ViewHolder(ItemAdminReviewBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
