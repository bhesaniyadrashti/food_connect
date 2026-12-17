package com.foodconnect.app.adapters;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ItemAdminNgoBinding;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.DialogUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter displaying NGO verification requests with certificate preview and Approve/Reject actions.
 */
public class AdminNgoAdapter extends RecyclerView.Adapter<AdminNgoAdapter.NgoViewHolder> {

    public interface OnNgoActionListener {
        void onViewCertificate(User ngo);
        void onApprove(User ngo);
        void onReject(User ngo);
    }

    private final List<User> items = new ArrayList<>();
    private final OnNgoActionListener listener;

    public AdminNgoAdapter(OnNgoActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<User> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public NgoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemAdminNgoBinding binding = ItemAdminNgoBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new NgoViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull NgoViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class NgoViewHolder extends RecyclerView.ViewHolder {
        private final ItemAdminNgoBinding binding;

        NgoViewHolder(ItemAdminNgoBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(User ngo) {
            Context context = binding.getRoot().getContext();
            binding.tvNgoName.setText(ngo.getName());
            binding.tvNgoRegNo.setText(context.getString(
                    R.string.label_ngo_reg_format,
                    ngo.getRegNo() != null && !ngo.getRegNo().isEmpty() ? ngo.getRegNo() : "-"
            ));
            binding.tvNgoEmail.setText(ngo.getEmail());
            binding.tvNgoPhone.setText(ngo.getPhone());

            String statusLabel;
            int badgeColorRes;
            if (ngo.isApproved()) {
                statusLabel = context.getString(R.string.status_approved);
                badgeColorRes = R.color.status_completed;
                binding.btnApproveNgo.setVisibility(View.GONE);
                binding.btnRejectNgo.setVisibility(View.VISIBLE);
            } else if (ngo.isNgoRejected()) {
                statusLabel = context.getString(R.string.status_rejected);
                badgeColorRes = R.color.status_cancelled;
                binding.btnApproveNgo.setVisibility(View.VISIBLE);
                binding.btnRejectNgo.setVisibility(View.GONE);
            } else {
                statusLabel = context.getString(R.string.status_pending);
                badgeColorRes = R.color.status_picked_up;
                binding.btnApproveNgo.setVisibility(View.VISIBLE);
                binding.btnRejectNgo.setVisibility(View.VISIBLE);
            }

            binding.tvNgoStatusBadge.setText(statusLabel);
            Drawable bg = binding.tvNgoStatusBadge.getBackground();
            if (bg != null) {
                Drawable wrapped = DrawableCompat.wrap(bg.mutate());
                DrawableCompat.setTint(wrapped, ContextCompat.getColor(context, badgeColorRes));
                binding.tvNgoStatusBadge.setBackground(wrapped);
            }

            if (ngo.isNgoRejected() && ngo.getRejectionReason() != null && !ngo.getRejectionReason().isEmpty()) {
                binding.tvRejectionReason.setVisibility(View.VISIBLE);
                binding.tvRejectionReason.setText(
                        context.getString(R.string.rejected_reason_format, ngo.getRejectionReason()));
            } else {
                binding.tvRejectionReason.setVisibility(View.GONE);
            }

            String certUrl = ngo.getCertificateUrl();
            Glide.with(context)
                    .load(certUrl != null && !certUrl.isEmpty() ? certUrl : null)
                    .placeholder(R.drawable.ic_empty_box)
                    .fallback(R.drawable.ic_empty_box)
                    .error(R.drawable.ic_empty_box)
                    .centerCrop()
                    .into(binding.ivCertificateThumb);

            DialogUtil.setSafeOnClickListener(binding.ivCertificateThumb, v -> listener.onViewCertificate(ngo));
            DialogUtil.setSafeOnClickListener(binding.btnViewCertificate, v -> listener.onViewCertificate(ngo));
            DialogUtil.setSafeOnClickListener(binding.btnApproveNgo, v -> listener.onApprove(ngo));
            DialogUtil.setSafeOnClickListener(binding.btnRejectNgo, v -> listener.onReject(ngo));
        }
    }
}
