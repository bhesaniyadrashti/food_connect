package com.foodconnect.app.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ItemNotificationBinding;
import com.foodconnect.app.models.AppNotification;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.DialogUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter displaying received notifications with unread highlights and relative timestamps.
 */
public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.NotificationViewHolder> {

    public interface OnNotificationClickListener {
        void onNotificationClick(AppNotification notification);
    }

    private final List<AppNotification> items = new ArrayList<>();
    private final OnNotificationClickListener listener;

    public NotificationAdapter(OnNotificationClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<AppNotification> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    public List<AppNotification> getCurrentItems() {
        return new ArrayList<>(items);
    }

    @NonNull
    @Override
    public NotificationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemNotificationBinding binding = ItemNotificationBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new NotificationViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull NotificationViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class NotificationViewHolder extends RecyclerView.ViewHolder {
        private final ItemNotificationBinding binding;

        NotificationViewHolder(ItemNotificationBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(AppNotification notification) {
            Context context = binding.getRoot().getContext();
            binding.tvNotifTitle.setText(notification.getTitle());
            binding.tvNotifMessage.setText(notification.getMessage());
            String rel = DateUtil.getRelativeTimeAgo(notification.getCreatedAt());
            String exact = DateUtil.formatTimestamp(notification.getCreatedAt());
            String timeLine = exact.isEmpty() ? rel : (rel.isEmpty() ? exact : rel + " • " + exact);
            if (notification.getDonationId() != null && !notification.getDonationId().isEmpty()) {
                timeLine = timeLine + "  •  Tap for food details";
            }
            binding.tvNotifTime.setText(timeLine);
            binding.ivTypeIcon.setImageResource(resolveTypeIcon(notification.getType()));

            boolean isUnread = !notification.isRead();
            binding.viewUnreadDot.setVisibility(isUnread ? View.VISIBLE : View.GONE);
            binding.cardNotification.setCardBackgroundColor(ContextCompat.getColor(
                    context,
                    isUnread ? R.color.md_theme_secondaryContainer : R.color.md_theme_surface
            ));

            DialogUtil.setSafeOnClickListener(binding.getRoot(), v -> listener.onNotificationClick(notification));
        }

        private int resolveTypeIcon(String type) {
            if (Constants.NOTIF_TYPE_NEW_DONATION.equals(type)) {
                return R.drawable.ic_food_logo;
            }
            if (Constants.NOTIF_TYPE_URGENT_EXPIRY.equals(type)
                    || Constants.NOTIF_TYPE_CRITICAL_EXPIRY.equals(type)
                    || Constants.NOTIF_TYPE_EXPIRY_SOON.equals(type)
                    || Constants.NOTIF_TYPE_FOOD_EXPIRED.equals(type)) {
                return R.drawable.ic_time;
            }
            if (Constants.NOTIF_TYPE_DONATION_ACCEPTED.equals(type)
                    || Constants.NOTIF_TYPE_DONATION_STATUS.equals(type)) {
                return R.drawable.ic_pickup;
            }
            if (Constants.NOTIF_TYPE_NGO_APPROVAL.equals(type)
                    || Constants.NOTIF_TYPE_VERIFICATION_UPDATE.equals(type)) {
                return R.drawable.ic_verified;
            }
            return R.drawable.ic_notifications;
        }
    }
}
