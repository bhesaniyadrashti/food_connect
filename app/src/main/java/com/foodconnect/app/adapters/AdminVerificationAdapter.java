package com.foodconnect.app.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ItemVerificationRequestBinding;
import com.foodconnect.app.models.VerificationRequest;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.DialogUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter displaying NGO and Business/Individual Donor verification badge requests for Admin review.
 */
public class AdminVerificationAdapter extends RecyclerView.Adapter<AdminVerificationAdapter.ViewHolder> {

    public interface OnVerificationActionListener {
        void onApprove(VerificationRequest request);
        void onReject(VerificationRequest request);
    }

    private final List<VerificationRequest> items = new ArrayList<>();
    private final OnVerificationActionListener listener;

    public AdminVerificationAdapter(@NonNull OnVerificationActionListener listener) {
        this.listener = listener;
    }

    public void setItems(@NonNull List<VerificationRequest> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemVerificationRequestBinding binding = ItemVerificationRequestBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        VerificationRequest req = items.get(position);
        Context ctx = holder.itemView.getContext();

        String display = req.getBusinessOrOrgName() != null && !req.getBusinessOrOrgName().isEmpty()
                ? req.getBusinessOrOrgName()
                : (req.getUserName() != null ? req.getUserName() : ctx.getString(R.string.label_unknown_user));
        holder.binding.tvApplicantName.setText(display);
        holder.binding.tvRequestedBadge.setText(ctx.getString(
                R.string.label_requested_badge_format,
                req.getRequestedBadge() != null ? req.getRequestedBadge() : ""));

        StringBuilder meta = new StringBuilder();
        meta.append(req.getUserRole() != null ? req.getUserRole() : "");
        if (req.getRegNo() != null && !req.getRegNo().isEmpty()) {
            meta.append(" • Reg: ").append(req.getRegNo());
        }
        if (req.getCreatedAt() != null) {
            meta.append(" • ").append(DateUtil.getRelativeTimeAgo(req.getCreatedAt()));
        }
        holder.binding.tvApplicantMeta.setText(meta.toString());

        if (req.getNotes() != null && !req.getNotes().trim().isEmpty()) {
            holder.binding.tvVerificationNotes.setText(req.getNotes().trim());
            holder.binding.tvVerificationNotes.setVisibility(View.VISIBLE);
        } else {
            holder.binding.tvVerificationNotes.setVisibility(View.GONE);
        }

        if (req.getDocumentUrl() != null && !req.getDocumentUrl().isEmpty()) {
            holder.binding.ivVerificationDoc.setVisibility(View.VISIBLE);
            Glide.with(ctx)
                    .load(req.getDocumentUrl())
                    .centerCrop()
                    .into(holder.binding.ivVerificationDoc);
        } else {
            holder.binding.ivVerificationDoc.setVisibility(View.GONE);
        }

        String status = req.getStatus() != null ? req.getStatus() : Constants.VERIFICATION_PENDING;
        holder.binding.chipVerificationStatus.setText(status);
        int bgColor = R.color.md_theme_tertiary;
        if (Constants.VERIFICATION_APPROVED.equals(status)) {
            bgColor = R.color.md_theme_primary;
        } else if (Constants.VERIFICATION_REJECTED.equals(status)) {
            bgColor = R.color.md_theme_error;
        }
        holder.binding.chipVerificationStatus.setChipBackgroundColorResource(bgColor);
        holder.binding.chipVerificationStatus.setTextColor(ContextCompat.getColor(ctx, R.color.color_white));

        boolean isPending = Constants.VERIFICATION_PENDING.equals(status);
        holder.binding.layoutVerificationActions.setVisibility(isPending ? View.VISIBLE : View.GONE);

        DialogUtil.setSafeOnClickListener(holder.binding.btnApproveVerification, v -> listener.onApprove(req));
        DialogUtil.setSafeOnClickListener(holder.binding.btnRejectVerification, v -> listener.onReject(req));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemVerificationRequestBinding binding;

        ViewHolder(ItemVerificationRequestBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
