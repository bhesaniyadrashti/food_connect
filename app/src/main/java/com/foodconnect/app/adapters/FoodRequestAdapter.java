package com.foodconnect.app.adapters;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ItemFoodRequestBinding;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.DonationStatusUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reusable adapter rendering FoodRequest items for both Donors (reviewing incoming requests)
 * and NGOs/Receivers (tracking their submitted requests).
 */
public class FoodRequestAdapter extends RecyclerView.Adapter<FoodRequestAdapter.RequestViewHolder> {

    public interface OnRequestActionListener {
        void onItemClick(FoodRequest request);
        void onAccept(FoodRequest request);
        void onReject(FoodRequest request);
        void onSchedulePickup(FoodRequest request);
        void onMarkPickedUp(FoodRequest request);
        void onMarkHandedOver(FoodRequest request);
        void onConfirmReceived(FoodRequest request);
        void onMarkCompleted(FoodRequest request);
        void onCancel(FoodRequest request);
        void onRateCounterpart(FoodRequest request);
    }

    private final List<FoodRequest> items = new ArrayList<>();
    private final boolean isDonorMode;
    private boolean readOnly = false;
    private final OnRequestActionListener listener;

    public void setReadOnly(boolean readOnly) {
        this.readOnly = readOnly;
    }

    public FoodRequestAdapter(boolean isDonorMode, OnRequestActionListener listener) {
        this.isDonorMode = isDonorMode;
        this.listener = listener;
    }

    public void submitList(List<FoodRequest> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public RequestViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemFoodRequestBinding binding = ItemFoodRequestBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new RequestViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull RequestViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class RequestViewHolder extends RecyclerView.ViewHolder {
        private final ItemFoodRequestBinding binding;

        RequestViewHolder(ItemFoodRequestBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(FoodRequest req) {
            Context context = binding.getRoot().getContext();

            if (isDonorMode) {
                binding.tvPrimaryTitle.setText(String.format(
                        Locale.getDefault(),
                        "Requester: %s (%s)",
                        req.getRequesterName() != null ? req.getRequesterName() : "User",
                        req.getFormattedRequesterRole()
                ));
            } else {
                binding.tvPrimaryTitle.setText(req.getDonationTitle());
            }

            String unit = req.getUnit() != null && !req.getUnit().isEmpty() ? req.getUnit() : "Meals";
            int acceptedQty = req.getEffectiveAcceptedQuantity();
            int completedQty = req.getEffectiveCompletedQuantity();
            if (isDonorMode) {
                if (Constants.REQ_STATUS_COMPLETED.equals(req.getStatus())) {
                    binding.tvRequestMeta.setText(String.format(
                            Locale.getDefault(),
                            "Completed: %d %s (Accepted: %d, Requested: %d)  •  %s",
                            completedQty, unit, acceptedQty, req.getRequestedQuantity(),
                            req.getRequesterPhone() != null ? req.getRequesterPhone() : ""
                    ));
                } else if (acceptedQty > 0) {
                    binding.tvRequestMeta.setText(String.format(
                            Locale.getDefault(),
                            "Accepted: %d %s (Requested: %d)  •  %s",
                            acceptedQty, unit, req.getRequestedQuantity(),
                            req.getRequesterPhone() != null ? req.getRequesterPhone() : ""
                    ));
                } else {
                    binding.tvRequestMeta.setText(String.format(
                            Locale.getDefault(),
                            "Requested: %d %s  •  %s",
                            req.getRequestedQuantity(),
                            unit,
                            req.getRequesterPhone() != null ? req.getRequesterPhone() : ""
                    ));
                }
            } else {
                String donorLabel = req.getDonorName() != null ? req.getDonorName() : "Donor";
                if (Constants.REQ_STATUS_COMPLETED.equals(req.getStatus())) {
                    binding.tvRequestMeta.setText(String.format(
                            Locale.getDefault(),
                            "Received: %d %s (Accepted: %d)  •  Donated by: %s",
                            completedQty, unit, acceptedQty, donorLabel
                    ));
                } else {
                    binding.tvRequestMeta.setText(String.format(
                            Locale.getDefault(),
                            "Requested: %d %s  •  Donated by: %s",
                            req.getRequestedQuantity(),
                            unit,
                            donorLabel
                    ));
                }
            }

            // Show explicit Accepted By identity without ever confusing Donor with NGO
            String st = req.getStatus();
            boolean showAcceptedBy = acceptedQty > 0
                    || Constants.REQ_STATUS_ACCEPTED.equals(st)
                    || Constants.REQ_STATUS_PICKUP_SCHEDULED.equals(st)
                    || Constants.REQ_STATUS_PICKED_UP.equals(st)
                    || Constants.REQ_STATUS_HANDED_OVER.equals(st)
                    || Constants.REQ_STATUS_AWAITING_CONFIRMATION.equals(st)
                    || Constants.REQ_STATUS_COMPLETED.equals(st);
            if (showAcceptedBy) {
                String accName = req.getEffectiveAcceptedByName();
                String accRole = req.getEffectiveAcceptedByRole();
                binding.tvAcceptedByInfo.setVisibility(View.VISIBLE);
                binding.tvAcceptedByInfo.setText(isDonorMode
                        ? "Accepted By: You / " + accName + " (" + accRole + ")"
                        : "Accepted By: " + accName + " (" + accRole + ")");
            } else {
                binding.tvAcceptedByInfo.setVisibility(View.GONE);
            }

            if (Constants.REQ_STATUS_COMPLETED.equals(st) && req.getCompletedAt() != null) {
                binding.tvRequestDate.setText("Requested: " + DateUtil.formatTimestamp(req.getCreatedAt())
                        + "  •  Completed: " + DateUtil.formatTimestamp(req.getCompletedAt()));
            } else {
                binding.tvRequestDate.setText(DateUtil.formatTimestamp(req.getCreatedAt()));
            }

            if (req.getPickupSlotText() != null && !req.getPickupSlotText().isEmpty()) {
                binding.tvPickupSlot.setVisibility(View.VISIBLE);
                binding.tvPickupSlot.setText(context.getString(
                        R.string.label_pickup_slot_format, req.getPickupSlotText()));
            } else {
                binding.tvPickupSlot.setVisibility(View.GONE);
            }

            if (req.getMessage() != null && !req.getMessage().isEmpty()) {
                binding.tvRequestMessage.setVisibility(View.VISIBLE);
                binding.tvRequestMessage.setText(req.getMessage());
            } else {
                binding.tvRequestMessage.setVisibility(View.GONE);
            }

            binding.tvRequestStatus.setText(req.getStatus());
            Drawable bg = binding.tvRequestStatus.getBackground();
            if (bg != null) {
                Drawable wrapped = DrawableCompat.wrap(bg.mutate());
                DrawableCompat.setTint(wrapped, DonationStatusUtil.getStatusColor(context, req.getStatus()));
                binding.tvRequestStatus.setBackground(wrapped);
            }

            bindActionButtons(req);
            DialogUtil.setSafeOnClickListener(binding.getRoot(), v -> listener.onItemClick(req));
        }

        private void bindActionButtons(FoodRequest req) {
            binding.btnPrimaryAction.setVisibility(View.GONE);
            binding.btnSecondaryAction.setVisibility(View.GONE);
            if (readOnly) {
                return;
            }

            String status = req.getStatus();
            if (isDonorMode) {
                if (Constants.REQ_STATUS_PENDING.equals(status)) {
                    binding.btnPrimaryAction.setVisibility(View.VISIBLE);
                    binding.btnPrimaryAction.setText(R.string.btn_approve);
                    DialogUtil.setSafeOnClickListener(binding.btnPrimaryAction, v -> listener.onAccept(req));

                    binding.btnSecondaryAction.setVisibility(View.VISIBLE);
                    binding.btnSecondaryAction.setText(R.string.btn_reject);
                    DialogUtil.setSafeOnClickListener(binding.btnSecondaryAction, v -> listener.onReject(req));
                } else if (Constants.REQ_STATUS_ACCEPTED.equals(status)) {
                    binding.btnPrimaryAction.setVisibility(View.VISIBLE);
                    binding.btnPrimaryAction.setText(R.string.btn_schedule_pickup);
                    DialogUtil.setSafeOnClickListener(binding.btnPrimaryAction, v -> listener.onSchedulePickup(req));

                    binding.btnSecondaryAction.setVisibility(View.VISIBLE);
                    binding.btnSecondaryAction.setText(R.string.action_cancel);
                    DialogUtil.setSafeOnClickListener(binding.btnSecondaryAction, v -> listener.onCancel(req));
                } else if (Constants.REQ_STATUS_PICKUP_SCHEDULED.equals(status)) {
                    binding.btnPrimaryAction.setVisibility(View.VISIBLE);
                    binding.btnPrimaryAction.setText(R.string.btn_mark_handed_over);
                    DialogUtil.setSafeOnClickListener(binding.btnPrimaryAction, v -> listener.onMarkHandedOver(req));

                    binding.btnSecondaryAction.setVisibility(View.VISIBLE);
                    binding.btnSecondaryAction.setText(R.string.action_cancel);
                    DialogUtil.setSafeOnClickListener(binding.btnSecondaryAction, v -> listener.onCancel(req));
                } else if (Constants.REQ_STATUS_PICKED_UP.equals(status)) {
                    binding.btnPrimaryAction.setVisibility(View.VISIBLE);
                    binding.btnPrimaryAction.setText(R.string.btn_mark_handed_over);
                    DialogUtil.setSafeOnClickListener(binding.btnPrimaryAction, v -> listener.onMarkHandedOver(req));
                } else if (Constants.REQ_STATUS_AWAITING_CONFIRMATION.equals(status)
                        || Constants.REQ_STATUS_HANDED_OVER.equals(status)) {
                    binding.btnPrimaryAction.setVisibility(View.VISIBLE);
                    binding.btnPrimaryAction.setText(R.string.btn_mark_completed);
                    DialogUtil.setSafeOnClickListener(binding.btnPrimaryAction, v -> listener.onMarkCompleted(req));
                } else if (Constants.REQ_STATUS_COMPLETED.equals(status) && !req.isDonorRated()) {
                    binding.btnPrimaryAction.setVisibility(View.VISIBLE);
                    binding.btnPrimaryAction.setText(R.string.btn_rate_collector);
                    DialogUtil.setSafeOnClickListener(binding.btnPrimaryAction, v -> listener.onRateCounterpart(req));
                }
            } else {
                if (Constants.REQ_STATUS_PENDING.equals(status)) {
                    binding.btnSecondaryAction.setVisibility(View.VISIBLE);
                    binding.btnSecondaryAction.setText(R.string.btn_cancel_pickup);
                    DialogUtil.setSafeOnClickListener(binding.btnSecondaryAction, v -> listener.onCancel(req));
                } else if (Constants.REQ_STATUS_ACCEPTED.equals(status)) {
                    binding.btnPrimaryAction.setVisibility(View.VISIBLE);
                    binding.btnPrimaryAction.setText(R.string.btn_schedule_pickup);
                    DialogUtil.setSafeOnClickListener(binding.btnPrimaryAction, v -> listener.onSchedulePickup(req));

                    binding.btnSecondaryAction.setVisibility(View.VISIBLE);
                    binding.btnSecondaryAction.setText(R.string.btn_cancel_pickup);
                    DialogUtil.setSafeOnClickListener(binding.btnSecondaryAction, v -> listener.onCancel(req));
                } else if (Constants.REQ_STATUS_PICKUP_SCHEDULED.equals(status)) {
                    binding.btnPrimaryAction.setVisibility(View.VISIBLE);
                    binding.btnPrimaryAction.setText(R.string.btn_confirm_received);
                    DialogUtil.setSafeOnClickListener(binding.btnPrimaryAction, v -> listener.onConfirmReceived(req));

                    binding.btnSecondaryAction.setVisibility(View.VISIBLE);
                    binding.btnSecondaryAction.setText(R.string.btn_cancel_pickup);
                    DialogUtil.setSafeOnClickListener(binding.btnSecondaryAction, v -> listener.onCancel(req));
                } else if (Constants.REQ_STATUS_PICKED_UP.equals(status)
                        || Constants.REQ_STATUS_HANDED_OVER.equals(status)
                        || Constants.REQ_STATUS_AWAITING_CONFIRMATION.equals(status)) {
                    binding.btnPrimaryAction.setVisibility(View.VISIBLE);
                    binding.btnPrimaryAction.setText(R.string.btn_confirm_received);
                    DialogUtil.setSafeOnClickListener(binding.btnPrimaryAction, v -> listener.onConfirmReceived(req));
                } else if (Constants.REQ_STATUS_COMPLETED.equals(status) && !req.isRequesterRated()) {
                    binding.btnPrimaryAction.setVisibility(View.VISIBLE);
                    binding.btnPrimaryAction.setText(R.string.btn_rate_donor);
                    DialogUtil.setSafeOnClickListener(binding.btnPrimaryAction, v -> listener.onRateCounterpart(req));
                }
            }
        }
    }
}
