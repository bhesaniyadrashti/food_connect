package com.foodconnect.app.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.foodconnect.app.R;
import com.foodconnect.app.databinding.FragmentImpactDashboardBinding;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.User;
import com.foodconnect.app.models.VerificationRequest;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DateUtil;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.ImpactCalculator;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.viewmodels.AdminViewModel;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Role-based Food Donation Impact Dashboard showing real completed-transaction metrics,
 * date range filtering (Week / Month / 3 Months / Year / Custom), bar charts, and breakdowns.
 */
public class ImpactDashboardFragment extends Fragment {

    private FragmentImpactDashboardBinding binding;
    private int selectedRange = ImpactCalculator.RANGE_ALL;
    private long customStartMs = 0L;
    private long customEndMs = 0L;

    private User currentUser;
    private final List<User> loadedUsers = new ArrayList<>();
    private final List<Donation> loadedDonations = new ArrayList<>();
    private final List<FoodRequest> loadedRequests = new ArrayList<>();
    private final List<VerificationRequest> loadedVerifications = new ArrayList<>();
    private final Map<String, User> userById = new HashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentImpactDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.swipeRefreshImpact.setColorSchemeResources(R.color.md_theme_primary);
        binding.swipeRefreshImpact.setOnRefreshListener(this::loadRoleImpactData);

        binding.chipGroupDateFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipRangeCustom) {
                openCustomDateRangePicker();
                return;
            }
            if (id == R.id.chipRangeWeek) selectedRange = ImpactCalculator.RANGE_WEEK;
            else if (id == R.id.chipRangeMonth) selectedRange = ImpactCalculator.RANGE_MONTH;
            else if (id == R.id.chipRange3Months) selectedRange = ImpactCalculator.RANGE_3_MONTHS;
            else if (id == R.id.chipRangeYear) selectedRange = ImpactCalculator.RANGE_YEAR;
            else selectedRange = ImpactCalculator.RANGE_ALL;
            renderMetrics();
        });

        loadRoleImpactData();
    }

    private void openCustomDateRangePicker() {
        MaterialDatePicker<androidx.core.util.Pair<Long, Long>> picker =
                MaterialDatePicker.Builder.dateRangePicker()
                        .setTitleText(R.string.impact_date_custom)
                        .build();
        picker.addOnPositiveButtonClickListener(selection -> {
            if (selection != null && selection.first != null && selection.second != null) {
                customStartMs = selection.first;
                // Include full end day
                customEndMs = selection.second + 86_399_999L;
                selectedRange = ImpactCalculator.RANGE_CUSTOM;
                renderMetrics();
            }
        });
        picker.show(getParentFragmentManager(), "IMPACT_DATE_RANGE");
    }

    private void loadRoleImpactData() {
        FirebaseUser authUser = FirebaseAuth.getInstance().getCurrentUser();
        if (authUser == null) return;
        if (!NetworkUtil.isNetworkAvailable(requireContext())) {
            binding.swipeRefreshImpact.setRefreshing(false);
            DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
            return;
        }

        binding.swipeRefreshImpact.setRefreshing(true);
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String uid = authUser.getUid();

        db.collection(Constants.COLLECTION_USERS).document(uid).get()
                .addOnSuccessListener(userDoc -> {
                    currentUser = userDoc.toObject(User.class);
                    if (currentUser == null) {
                        if (isAdded()) binding.swipeRefreshImpact.setRefreshing(false);
                        return;
                    }
                    currentUser.setUid(uid);
                    String role = currentUser.getRole();

                    if (Constants.ROLE_ADMIN.equals(role)) {
                        loadAdminCollections(db);
                    } else if (Constants.ROLE_DONOR.equals(role)) {
                        loadDonorCollections(db, uid);
                    } else {
                        loadCollectorCollections(db, uid);
                    }
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) {
                        binding.swipeRefreshImpact.setRefreshing(false);
                        DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_generic));
                    }
                });
    }

    private void loadAdminCollections(FirebaseFirestore db) {
        Task<QuerySnapshot> tUsers = db.collection(Constants.COLLECTION_USERS).get();
        Task<QuerySnapshot> tDon = db.collection(Constants.COLLECTION_DONATIONS).get();
        Task<QuerySnapshot> tReq = db.collection(Constants.COLLECTION_FOOD_REQUESTS).get();
        Task<QuerySnapshot> tVer = db.collection(Constants.COLLECTION_VERIFICATION_REQUESTS).get();

        Tasks.whenAllComplete(tUsers, tDon, tReq, tVer).addOnCompleteListener(all -> {
            if (!isAdded()) return;
            binding.swipeRefreshImpact.setRefreshing(false);
            loadedUsers.clear();
            userById.clear();
            if (tUsers.isSuccessful()) {
                for (DocumentSnapshot doc : tUsers.getResult().getDocuments()) {
                    User u = doc.toObject(User.class);
                    if (u != null) {
                        u.setUid(doc.getId());
                        loadedUsers.add(u);
                        userById.put(u.getUid(), u);
                    }
                }
            }
            loadedDonations.clear();
            if (tDon.isSuccessful()) {
                for (DocumentSnapshot doc : tDon.getResult().getDocuments()) {
                    Donation d = doc.toObject(Donation.class);
                    if (d != null) {
                        d.setId(doc.getId());
                        loadedDonations.add(d);
                    }
                }
            }
            loadedRequests.clear();
            if (tReq.isSuccessful()) {
                for (DocumentSnapshot doc : tReq.getResult().getDocuments()) {
                    FoodRequest r = doc.toObject(FoodRequest.class);
                    if (r != null) {
                        r.setId(doc.getId());
                        loadedRequests.add(r);
                    }
                }
            }
            loadedVerifications.clear();
            if (tVer.isSuccessful()) {
                for (DocumentSnapshot doc : tVer.getResult().getDocuments()) {
                    VerificationRequest vr = doc.toObject(VerificationRequest.class);
                    if (vr != null) {
                        vr.setId(doc.getId());
                        loadedVerifications.add(vr);
                    }
                }
            }
            renderMetrics();
        });
    }

    private void loadDonorCollections(FirebaseFirestore db, String uid) {
        Task<QuerySnapshot> tDon = db.collection(Constants.COLLECTION_DONATIONS).whereEqualTo("donorId", uid).get();
        Task<QuerySnapshot> tReq = db.collection(Constants.COLLECTION_FOOD_REQUESTS).whereEqualTo("donorId", uid).get();

        Tasks.whenAllComplete(tDon, tReq).addOnCompleteListener(all -> {
            if (!isAdded()) return;
            binding.swipeRefreshImpact.setRefreshing(false);
            loadedDonations.clear();
            if (tDon.isSuccessful()) {
                for (DocumentSnapshot doc : tDon.getResult().getDocuments()) {
                    Donation d = doc.toObject(Donation.class);
                    if (d != null) {
                        d.setId(doc.getId());
                        loadedDonations.add(d);
                    }
                }
            }
            loadedRequests.clear();
            if (tReq.isSuccessful()) {
                for (DocumentSnapshot doc : tReq.getResult().getDocuments()) {
                    FoodRequest r = doc.toObject(FoodRequest.class);
                    if (r != null) {
                        r.setId(doc.getId());
                        loadedRequests.add(r);
                    }
                }
            }
            renderMetrics();
        });
    }

    private void loadCollectorCollections(FirebaseFirestore db, String uid) {
        Task<QuerySnapshot> tReq = db.collection(Constants.COLLECTION_FOOD_REQUESTS).whereEqualTo("requesterId", uid).get();
        Task<QuerySnapshot> tUsers = db.collection(Constants.COLLECTION_USERS).get();

        Tasks.whenAllComplete(tReq, tUsers).addOnCompleteListener(all -> {
            if (!isAdded()) return;
            binding.swipeRefreshImpact.setRefreshing(false);
            userById.clear();
            if (tUsers.isSuccessful()) {
                for (DocumentSnapshot doc : tUsers.getResult().getDocuments()) {
                    User u = doc.toObject(User.class);
                    if (u != null) {
                        u.setUid(doc.getId());
                        userById.put(u.getUid(), u);
                    }
                }
            }
            loadedRequests.clear();
            if (tReq.isSuccessful()) {
                for (DocumentSnapshot doc : tReq.getResult().getDocuments()) {
                    FoodRequest r = doc.toObject(FoodRequest.class);
                    if (r != null) {
                        r.setId(doc.getId());
                        loadedRequests.add(r);
                    }
                }
            }
            renderMetrics();
        });
    }

    private void renderMetrics() {
        if (binding == null || currentUser == null) return;
        long now = System.currentTimeMillis();
        long[] bounds = ImpactCalculator.resolveDateBounds(selectedRange, customStartMs, customEndMs, now);
        String role = currentUser.getRole();

        if (Constants.ROLE_ADMIN.equals(role)) {
            ImpactCalculator.AdminImpactMetrics m = ImpactCalculator.computeAdminImpact(
                    loadedUsers, loadedDonations, loadedRequests, loadedVerifications, bounds[0], bounds[1], now);
            bindAdminImpact(m);
        } else if (Constants.ROLE_DONOR.equals(role)) {
            ImpactCalculator.DonorImpactMetrics m = ImpactCalculator.computeDonorImpact(
                    currentUser, currentUser.getUid(), loadedDonations, loadedRequests, bounds[0], bounds[1], now);
            bindDonorImpact(m);
        } else if (Constants.ROLE_NGO.equals(role)) {
            ImpactCalculator.NgoImpactMetrics m = ImpactCalculator.computeNgoImpact(
                    currentUser.getUid(), loadedRequests, userById, bounds[0], bounds[1], now);
            bindNgoImpact(m);
        } else {
            ImpactCalculator.ReceiverImpactMetrics m = ImpactCalculator.computeReceiverImpact(
                    currentUser.getUid(), loadedRequests, userById, bounds[0], bounds[1], now);
            bindReceiverImpact(m);
        }
    }

    private void bindAdminImpact(ImpactCalculator.AdminImpactMetrics m) {
        binding.tvImpactHeaderTitle.setText("Admin Platform Impact");
        binding.tvImpactHeaderSubtitle.setText(String.format(
                Locale.US,
                "Registered Users: %d  •  Estimated Food Waste Prevented: %.1f kg",
                m.totalRegisteredUsers, m.estimatedFoodWastePreventedKg
        ));

        binding.tvKpi1Value.setText(String.valueOf(m.totalMealsDistributed));
        binding.tvKpi1Label.setText("Meals/Plates Distributed");
        binding.tvKpi2Value.setText(String.valueOf(m.completedRequests));
        binding.tvKpi2Label.setText("Completed Transactions");
        binding.tvKpi3Value.setText(String.valueOf(m.totalRegisteredReceivers));
        binding.tvKpi3Label.setText("Total Registered Receivers");
        binding.tvKpi4Value.setText(String.valueOf(m.receiversHelped));
        binding.tvKpi4Label.setText("Unique Receivers Helped");

        // Make Admin receiver cards navigate directly when inside AdminDashboardActivity
        if (requireActivity() instanceof AdminOverviewFragment.AdminNavigationHost) {
            AdminViewModel adminVm = new ViewModelProvider(requireActivity()).get(AdminViewModel.class);
            AdminOverviewFragment.AdminNavigationHost host = (AdminOverviewFragment.AdminNavigationHost) requireActivity();
            binding.cardKpi3.setOnClickListener(v -> {
                adminVm.setRequestedUserFilter(AdminUsersFragment.FILTER_RECEIVERS);
                host.navigateToDrawerSection(R.id.nav_admin_users);
            });
            binding.cardKpi4.setOnClickListener(v -> {
                adminVm.setRequestedUserFilter(AdminUsersFragment.FILTER_RECEIVERS_HELPED);
                host.navigateToDrawerSection(R.id.nav_admin_users);
            });
        }

        binding.tvDetailsHeading.setText("Platform Breakdown (All 25 Metrics)");
        binding.tvDetailedMetricsBody.setText(String.format(
                Locale.US,
                "• Total Registered Users: %d\n"
                        + "• Individual Donors: %d (Active: %d)  |  Business Donors: %d\n"
                        + "• Registered NGOs: %d (Active Approved: %d, Verified: %d, Helped: %d)\n"
                        + "• Registered Individual Receivers: %d (Active: %d, Helped: %d)\n"
                        + "• Suspended Accounts: %d  |  Verified Donors: %d  |  Pending Verifications: %d\n"
                        + "• Donations — Total: %d, Completed: %d, Active: %d, Expired: %d\n"
                        + "• Requests — Total: %d, Completed: %d, Pending: %d, Rejected/Unavail: %d\n"
                        + "• Monthly Donations: %d (%d meals)  |  Yearly Donations: %d (%d meals)\n"
                        + "• Estimated Food Waste Prevented: %.1f kg (calculated transparently per unit)",
                m.totalRegisteredUsers,
                m.totalIndividualDonors, m.activeDonors, m.totalBusinessDonors,
                m.totalRegisteredNgos, m.activeNgos, m.verifiedNgos, m.ngosHelped,
                m.totalRegisteredReceivers, m.activeReceivers, m.receiversHelped,
                m.suspendedUsers, m.verifiedDonors, m.pendingVerificationRequests,
                m.totalDonations, m.completedDonations, m.activeDonations, m.expiredDonations,
                m.totalFoodRequests, m.completedRequests, m.pendingRequests, m.rejectedRequests,
                m.monthlyDonations, m.monthlyMealsDistributed, m.yearlyDonations, m.yearlyMealsDistributed,
                m.estimatedFoodWastePreventedKg
        ));

        binding.tvChart1Title.setText("Monthly Completed Meals Distributed (Last 6 Months)");
        binding.chartPrimary.setData(m.monthlyMealsChart, R.color.md_theme_primary);

        binding.cardChart2.setVisibility(View.VISIBLE);
        binding.tvChart2Title.setText("Registered Users by Role");
        binding.chartSecondary.setData(m.rolesChart, R.color.md_theme_tertiary);

        StringBuilder catSb = new StringBuilder();
        for (ImpactCalculator.BarEntry e : m.categoryChart) {
            catSb.append("• ").append(e.label).append(": ").append((int) e.value).append(" donations\n");
        }
        binding.tvBreakdownTitle.setText("Food Category & Monthly Donation Activity");
        binding.tvBreakdownBody.setText(catSb.length() == 0 ? "No donations in selected date range." : catSb.toString().trim());
    }

    private void bindDonorImpact(ImpactCalculator.DonorImpactMetrics m) {
        binding.tvImpactHeaderTitle.setText(m.isBusinessDonor
                ? m.donorIdentity + " — Business Impact"
                : m.donorIdentity + " — Donor Impact");
        binding.tvImpactHeaderSubtitle.setText(String.format(
                Locale.US,
                "★ %.1f Rating  •  Estimated Waste Prevented: %.1f kg",
                m.averageRating, m.estimatedWastePreventedKg
        ));

        binding.tvKpi1Value.setText(String.valueOf(m.completedPickups));
        binding.tvKpi1Label.setText("Completed Pickups");
        binding.tvKpi2Value.setText(String.valueOf(m.completedMealsDistributed));
        binding.tvKpi2Label.setText("Meals/Plates Distributed");
        binding.tvKpi3Value.setText(String.valueOf(m.ngosHelped));
        binding.tvKpi3Label.setText("NGOs Helped");
        binding.tvKpi4Value.setText(String.valueOf(m.receiversHelped));
        binding.tvKpi4Label.setText("Receivers Helped");

        binding.tvDetailsHeading.setText(m.isBusinessDonor ? "Business Performance Summary" : "Donor Performance Summary");
        binding.tvDetailedMetricsBody.setText(String.format(
                Locale.US,
                "• Total Donations Published: %d (Completed: %d, Active: %d, Expired: %d, Cancelled: %d)\n"
                        + "• Requests — Pending: %d, In Progress: %d, Completed Transactions: %d\n"
                        + "• NGO Partnerships: %d  |  Individual Receivers Helped: %d\n"
                        + "• Monthly Donations: %d (%d completed tx)  |  Yearly: %d (%d completed tx)\n"
                        + "• Completed Distribution by Unit: %s",
                m.totalDonationsPublished, m.completedDonations, m.activeDonations, m.expiredDonations, m.cancelledDonations,
                m.pendingRequests, m.acceptedRequests, m.completedPickups,
                m.ngosHelped, m.receiversHelped,
                m.monthlyDonations, m.monthlyCompletedTransactions, m.yearlyDonations, m.yearlyCompletedTransactions,
                formatUnitMap(m.completedByUnit)
        ));

        binding.tvChart1Title.setText("Monthly Completed Portions Distributed");
        binding.chartPrimary.setData(m.monthlyChart, R.color.md_theme_primary);
        binding.cardChart2.setVisibility(View.GONE);

        binding.tvBreakdownTitle.setText("Recent Completed Distributions");
        StringBuilder sb = new StringBuilder();
        int max = Math.min(8, m.recentCompletedTransactions.size());
        for (int i = 0; i < max; i++) {
            FoodRequest r = m.recentCompletedTransactions.get(i);
            sb.append("• ").append(r.getDonationTitle())
                    .append(" — ").append(r.getEffectiveCompletedQuantity()).append(" ").append(r.getUnit())
                    .append(" → ").append(r.getRequesterName()).append(" (").append(r.getFormattedRequesterRole()).append(")\n");
        }
        binding.tvBreakdownBody.setText(sb.length() == 0 ? "No completed transactions in selected range." : sb.toString().trim());
    }

    private void bindNgoImpact(ImpactCalculator.NgoImpactMetrics m) {
        binding.tvImpactHeaderTitle.setText(currentUser.getDisplayIdentity() + " — NGO Impact");
        binding.tvImpactHeaderSubtitle.setText(String.format(
                Locale.US,
                "Supported by %d Donors (%d Businesses)  •  Monthly Pickups: %d",
                m.donorsSupportedBy, m.businessDonorsSupportedBy, m.monthlyPickups
        ));

        binding.tvKpi1Value.setText(String.valueOf(m.completedPickups));
        binding.tvKpi1Label.setText("Completed Pickups");
        binding.tvKpi2Value.setText(String.valueOf(m.totalMealsReceived));
        binding.tvKpi2Label.setText("Meals/Plates Received");
        binding.tvKpi3Value.setText(String.valueOf(m.donorsSupportedBy));
        binding.tvKpi3Label.setText("Donors Supported By");
        binding.tvKpi4Value.setText(String.valueOf(m.businessDonorsSupportedBy));
        binding.tvKpi4Label.setText("Business Donors");

        binding.tvDetailsHeading.setText("NGO Collection Statistics");
        binding.tvDetailedMetricsBody.setText(String.format(
                Locale.US,
                "• Total Requests: %d (Completed: %d, Active: %d, Pending: %d, Rejected/Unavail: %d, Cancelled: %d)\n"
                        + "• Monthly Collections: %d (%d meals)  |  Yearly: %d (%d meals)\n"
                        + "• Actual Quantities Received by Unit: %s",
                m.totalRequests, m.completedPickups, m.acceptedRequests, m.pendingRequests, m.rejectedRequests, m.cancelledRequests,
                m.monthlyPickups, m.monthlyMealsReceived, m.yearlyPickups, m.yearlyMealsReceived,
                formatUnitMap(m.receivedByUnit)
        ));

        binding.tvChart1Title.setText("Monthly Food Quantities Received");
        binding.chartPrimary.setData(m.monthlyChart, R.color.status_accepted);
        binding.cardChart2.setVisibility(View.GONE);

        binding.tvBreakdownTitle.setText("Donor-Wise Contributions");
        StringBuilder sb = new StringBuilder();
        for (ImpactCalculator.DonorContributionRow row : m.donorContributions) {
            String badge = row.verifiedBadge.isEmpty() ? "" : " ✓";
            sb.append("• ").append(row.donorName).append(badge)
                    .append(" (").append(row.donorTypeLabel).append(")\n  ")
                    .append(row.formatUnitsSummary()).append(" • ")
                    .append(row.completedTransactions).append(" completed tx")
                    .append(row.donorRating > 0 ? String.format(Locale.US, " • ★ %.1f", row.donorRating) : "")
                    .append("\n");
        }
        binding.tvBreakdownBody.setText(sb.length() == 0 ? "No completed NGO pickups yet." : sb.toString().trim());
    }

    private void bindReceiverImpact(ImpactCalculator.ReceiverImpactMetrics m) {
        binding.tvImpactHeaderTitle.setText(currentUser.getDisplayIdentity() + " — My Food Impact");
        binding.tvImpactHeaderSubtitle.setText(String.format(
                Locale.US,
                "%d completed requests  •  %d meals received  •  %d donors helped",
                m.completedRequests, m.totalMealsReceived, m.donorsWhoHelped
        ));

        binding.tvKpi1Value.setText(String.valueOf(m.completedRequests));
        binding.tvKpi1Label.setText("Completed Requests");
        binding.tvKpi2Value.setText(String.valueOf(m.totalMealsReceived));
        binding.tvKpi2Label.setText("Meals/Plates Received");
        binding.tvKpi3Value.setText(String.valueOf(m.donorsWhoHelped));
        binding.tvKpi3Label.setText("Donors Who Helped");
        binding.tvKpi4Value.setText(String.valueOf(m.acceptedRequests + m.pendingRequests));
        binding.tvKpi4Label.setText("Active / Pending Requests");

        binding.tvDetailsHeading.setText("My Food Request Summary");
        binding.tvDetailedMetricsBody.setText(String.format(
                Locale.US,
                "• Total Requests: %d (Completed: %d, Active: %d, Pending: %d, Rejected/Unavail: %d, Cancelled: %d)\n"
                        + "• This Month: %d completed (%d meals)  |  This Year: %d completed (%d meals)\n"
                        + "• Received Quantities: %s",
                m.totalRequests, m.completedRequests, m.acceptedRequests, m.pendingRequests, m.rejectedRequests, m.cancelledRequests,
                m.monthlyCompleted, m.monthlyMealsReceived, m.yearlyCompleted, m.yearlyMealsReceived,
                formatUnitMap(m.receivedByUnit)
        ));

        binding.tvChart1Title.setText("Monthly Food Received");
        binding.chartPrimary.setData(m.monthlyChart, R.color.md_theme_primary);
        binding.cardChart2.setVisibility(View.GONE);

        binding.tvBreakdownTitle.setText("Recent Completed Collections & Donor History");
        StringBuilder sb = new StringBuilder();
        int max = Math.min(10, m.recentCompleted.size());
        for (int i = 0; i < max; i++) {
            FoodRequest r = m.recentCompleted.get(i);
            sb.append("• ").append(r.getDonationTitle())
                    .append(" — ").append(r.getEffectiveCompletedQuantity()).append(" ").append(r.getUnit())
                    .append(" • Donated by: ").append(r.getDonorName())
                    .append(" (").append(DateUtil.formatTimestamp(r.getCompletedAt())).append(")\n");
        }
        binding.tvBreakdownBody.setText(sb.length() == 0 ? "No completed food collections yet." : sb.toString().trim());
    }

    private String formatUnitMap(Map<String, Integer> map) {
        if (map.isEmpty()) return "0";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(e.getValue()).append(" ").append(e.getKey());
        }
        return sb.toString();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
