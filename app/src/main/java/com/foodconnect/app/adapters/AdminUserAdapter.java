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
import com.foodconnect.app.databinding.ItemAdminUserBinding;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter displaying platform users for Admin management (Block/Unblock and Delete).
 */
public class AdminUserAdapter extends RecyclerView.Adapter<AdminUserAdapter.UserViewHolder> {

    public interface OnUserActionListener {
        void onToggleBlock(User user);
        void onDeleteUser(User user);
        void onToggleFeatured(User user);
        void onViewProfile(User user);
    }

    private final List<User> items = new ArrayList<>();
    private final String currentAdminUid;
    private final OnUserActionListener listener;

    public AdminUserAdapter(String currentAdminUid, OnUserActionListener listener) {
        this.currentAdminUid = currentAdminUid != null ? currentAdminUid : "";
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
    public UserViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemAdminUserBinding binding = ItemAdminUserBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new UserViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull UserViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class UserViewHolder extends RecyclerView.ViewHolder {
        private final ItemAdminUserBinding binding;

        UserViewHolder(ItemAdminUserBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(User user) {
            Context context = binding.getRoot().getContext();
            boolean isSelf = currentAdminUid.equals(user.getUid());

            String displayName = user.getDisplayIdentity();
            if (user.isBusinessDonor() && user.getName() != null && !user.getName().isEmpty()) {
                displayName = displayName + " • " + user.getName();
            }
            if (isSelf) {
                displayName = displayName + " (" + context.getString(R.string.label_you_badge) + ")";
            }
            binding.tvUserName.setText(displayName);
            binding.tvUserEmail.setText(user.getEmail());

            String phoneText = user.getPhone() != null ? user.getPhone() : "";
            if (user.getVerificationBadge() != null && !user.getVerificationBadge().isEmpty()) {
                phoneText = phoneText + " • " + user.getVerificationBadge();
            }
            if (user.isFeatured()) {
                phoneText = phoneText + " • " + context.getString(R.string.label_featured_badge);
            }
            binding.tvUserPhone.setText(phoneText);

            String role = user.getRole() != null ? user.getRole() : Constants.ROLE_DONOR;
            binding.tvRoleBadge.setText(role);
            int roleColor = R.color.md_theme_primary;
            if (Constants.ROLE_NGO.equals(role) || Constants.ROLE_RECEIVER.equals(role)) {
                roleColor = R.color.status_accepted;
            } else if (Constants.ROLE_ADMIN.equals(role)) {
                roleColor = R.color.md_theme_tertiary;
            }
            Drawable bg = binding.tvRoleBadge.getBackground();
            if (bg != null) {
                Drawable wrapped = DrawableCompat.wrap(bg.mutate());
                DrawableCompat.setTint(wrapped, ContextCompat.getColor(context, roleColor));
                binding.tvRoleBadge.setBackground(wrapped);
            }

            if (user.getPhotoUrl() != null && !user.getPhotoUrl().isEmpty()) {
                Glide.with(context)
                        .load(user.getPhotoUrl())
                        .placeholder(R.drawable.ic_default_avatar)
                        .error(R.drawable.ic_default_avatar)
                        .circleCrop()
                        .into(binding.ivUserAvatar);
            } else {
                binding.ivUserAvatar.setImageResource(R.drawable.ic_default_avatar);
            }

            binding.tvBlockedBadge.setVisibility(user.isBlocked() ? View.VISIBLE : View.GONE);

            if (isSelf || Constants.ROLE_ADMIN.equals(role)) {
                binding.layoutUserActions.setVisibility(View.GONE);
            } else {
                binding.layoutUserActions.setVisibility(View.VISIBLE);
                if (Constants.ROLE_DONOR.equals(role)) {
                    binding.btnToggleFeatured.setVisibility(View.VISIBLE);
                    binding.btnToggleFeatured.setText(
                            user.isFeatured() ? R.string.btn_unfeature_donor : R.string.btn_feature_donor);
                } else {
                    binding.btnToggleFeatured.setVisibility(View.GONE);
                }
                binding.btnToggleBlock.setText(user.isBlocked() ? R.string.btn_unblock : R.string.btn_block);
                int blockColor = ContextCompat.getColor(
                        context,
                        user.isBlocked() ? R.color.md_theme_primary : R.color.md_theme_tertiary
                );
                binding.btnToggleBlock.setTextColor(blockColor);
                binding.btnToggleBlock.setIconTintResource(
                        user.isBlocked() ? R.color.md_theme_primary : R.color.md_theme_tertiary
                );
            }

            binding.getRoot().setOnClickListener(v -> listener.onViewProfile(user));
            DialogUtil.setSafeOnClickListener(binding.btnToggleFeatured, v -> listener.onToggleFeatured(user));
            DialogUtil.setSafeOnClickListener(binding.btnToggleBlock, v -> listener.onToggleBlock(user));
            DialogUtil.setSafeOnClickListener(binding.btnDeleteUser, v -> listener.onDeleteUser(user));
        }
    }
}
