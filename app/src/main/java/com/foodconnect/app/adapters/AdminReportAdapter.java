package com.foodconnect.app.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.ItemAdminReportBinding;
import com.foodconnect.app.models.Report;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.DialogUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Adapter displaying user-submitted reports and complaints in the Admin dashboard.
 */
public class AdminReportAdapter extends RecyclerView.Adapter<AdminReportAdapter.ReportViewHolder> {

    public interface OnReportActionListener {
        void onResolveReport(Report report);
    }

    private final List<Report> items = new ArrayList<>();
    private final Map<String, User> userMap = new HashMap<>();
    private final OnReportActionListener listener;

    public AdminReportAdapter(OnReportActionListener listener) {
        this.listener = listener;
    }

    public void setUserMap(Map<String, User> map) {
        userMap.clear();
        if (map != null) {
            userMap.putAll(map);
        }
        notifyDataSetChanged();
    }

    public void submitList(List<Report> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ReportViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemAdminReportBinding binding = ItemAdminReportBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ReportViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ReportViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class ReportViewHolder extends RecyclerView.ViewHolder {
        private final ItemAdminReportBinding binding;

        ReportViewHolder(ItemAdminReportBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(Report report) {
            Context context = binding.getRoot().getContext();
            User reporter = report.getUserId() != null ? userMap.get(report.getUserId()) : null;

            if (reporter != null) {
                binding.tvReporterName.setText(reporter.getName());
                binding.tvReporterMeta.setText(reporter.getRole() + "  •  " + reporter.getEmail());
            } else {
                binding.tvReporterName.setText(R.string.label_unknown_user);
                binding.tvReporterMeta.setText(report.getUserId() != null ? report.getUserId() : "");
            }

            binding.tvReportTime.setText(DateUtil.getRelativeTimeAgo(report.getCreatedAt()));
            binding.tvReportMessage.setText(report.getMessage());

            DialogUtil.setSafeOnClickListener(binding.btnResolveReport, v -> listener.onResolveReport(report));
        }
    }
}
