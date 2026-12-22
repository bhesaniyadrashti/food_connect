package com.foodconnect.app.viewmodels;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.foodconnect.app.models.AdminStats;
import com.foodconnect.app.models.BroadcastResult;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.Report;
import com.foodconnect.app.models.Review;
import com.foodconnect.app.models.User;
import com.foodconnect.app.models.VerificationRequest;
import com.foodconnect.app.repositories.AdminRepository;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.ImpactCalculator;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Shared ViewModel for Admin dashboard screens: exposes real-time users, donations,
 * reports, live platform statistics, and management mutations.
 */
public class AdminViewModel extends ViewModel {

    private final AdminRepository adminRepository;
    private final MutableLiveData<Resource<List<User>>> usersLiveData = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<Donation>>> donationsLiveData = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<Report>>> reportsLiveData = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<VerificationRequest>>> verificationsLiveData = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<FoodRequest>>> foodRequestsLiveData = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<Review>>> reviewsLiveData = new MutableLiveData<>();
    private final MutableLiveData<Map<String, User>> userMapLiveData = new MutableLiveData<>(new HashMap<>());
    private final MediatorLiveData<AdminStats> statsLiveData = new MediatorLiveData<>();
    private Integer requestedUserFilter = null;
    private String requestedDonationFilter = null;
    private Set<String> latestReceiversHelpedUids = Collections.emptySet();

    private ListenerRegistration usersListener;
    private ListenerRegistration donationsListener;
    private ListenerRegistration reportsListener;
    private ListenerRegistration verificationsListener;
    private ListenerRegistration foodRequestsListener;
    private ListenerRegistration reviewsListener;

    public AdminViewModel() {
        this.adminRepository = new AdminRepository();

        statsLiveData.addSource(usersLiveData, res -> {
            if (res != null && res.status == Resource.Status.SUCCESS && res.data != null) {
                Map<String, User> map = new HashMap<>();
                for (User u : res.data) {
                    if (u.getUid() != null) {
                        map.put(u.getUid(), u);
                    }
                }
                userMapLiveData.setValue(map);
            }
            recomputeStats();
        });
        statsLiveData.addSource(donationsLiveData, res -> recomputeStats());
        statsLiveData.addSource(foodRequestsLiveData, res -> recomputeStats());
        statsLiveData.addSource(verificationsLiveData, res -> recomputeStats());
    }

    public void setRequestedUserFilter(int filterCode) {
        this.requestedUserFilter = filterCode;
    }

    public Integer consumeRequestedUserFilter() {
        Integer f = requestedUserFilter;
        requestedUserFilter = null;
        return f;
    }

    public void setRequestedDonationFilter(String filterCode) {
        this.requestedDonationFilter = filterCode;
    }

    public String consumeRequestedDonationFilter() {
        String f = requestedDonationFilter;
        requestedDonationFilter = null;
        return f;
    }

    public Set<String> getReceiversHelpedUids() {
        return latestReceiversHelpedUids;
    }

    public LiveData<Resource<List<User>>> getAllUsers() {
        if (usersListener == null) {
            usersListener = adminRepository.observeAllUsers(usersLiveData);
        }
        return usersLiveData;
    }

    public void refreshUsers() {
        if (usersListener != null) {
            usersListener.remove();
            usersListener = null;
        }
        usersListener = adminRepository.observeAllUsers(usersLiveData);
    }

    public LiveData<Resource<List<Donation>>> getAllDonations() {
        if (donationsListener == null) {
            donationsListener = adminRepository.observeAllDonations(donationsLiveData);
        }
        return donationsLiveData;
    }

    public void refreshDonations() {
        if (donationsListener != null) {
            donationsListener.remove();
            donationsListener = null;
        }
        donationsListener = adminRepository.observeAllDonations(donationsLiveData);
    }

    public LiveData<Resource<List<Report>>> getAllReports() {
        if (reportsListener == null) {
            reportsListener = adminRepository.observeAllReports(reportsLiveData);
        }
        return reportsLiveData;
    }

    public void refreshReports() {
        if (reportsListener != null) {
            reportsListener.remove();
            reportsListener = null;
        }
        reportsListener = adminRepository.observeAllReports(reportsLiveData);
    }

    public LiveData<AdminStats> getAdminStats() {
        getAllUsers();
        getAllDonations();
        getAllFoodRequests();
        getVerificationRequests();
        return statsLiveData;
    }

    public LiveData<Resource<List<VerificationRequest>>> getVerificationRequests() {
        if (verificationsListener == null) {
            verificationsListener = adminRepository.observeVerificationRequests(verificationsLiveData);
        }
        return verificationsLiveData;
    }

    public void refreshVerificationRequests() {
        if (verificationsListener != null) {
            verificationsListener.remove();
            verificationsListener = null;
        }
        verificationsListener = adminRepository.observeVerificationRequests(verificationsLiveData);
    }

    public LiveData<Resource<List<FoodRequest>>> getAllFoodRequests() {
        if (foodRequestsListener == null) {
            foodRequestsListener = adminRepository.observeAllFoodRequests(foodRequestsLiveData);
        }
        return foodRequestsLiveData;
    }

    public void refreshFoodRequests() {
        if (foodRequestsListener != null) {
            foodRequestsListener.remove();
            foodRequestsListener = null;
        }
        foodRequestsListener = adminRepository.observeAllFoodRequests(foodRequestsLiveData);
    }

    public LiveData<Resource<List<Review>>> getAllReviews() {
        if (reviewsListener == null) {
            reviewsListener = adminRepository.observeAllReviews(reviewsLiveData);
        }
        return reviewsLiveData;
    }

    public void refreshReviews() {
        if (reviewsListener != null) {
            reviewsListener.remove();
            reviewsListener = null;
        }
        reviewsListener = adminRepository.observeAllReviews(reviewsLiveData);
    }

    public LiveData<Map<String, User>> getUserMap() {
        getAllUsers();
        return userMapLiveData;
    }

    private void recomputeStats() {
        Resource<List<User>> usersRes = usersLiveData.getValue();
        Resource<List<Donation>> donationsRes = donationsLiveData.getValue();
        Resource<List<FoodRequest>> reqsRes = foodRequestsLiveData.getValue();
        Resource<List<VerificationRequest>> verRes = verificationsLiveData.getValue();

        List<User> users = (usersRes != null && usersRes.data != null)
                ? usersRes.data : Collections.emptyList();
        List<Donation> donations = (donationsRes != null && donationsRes.data != null)
                ? donationsRes.data : Collections.emptyList();
        List<FoodRequest> requests = (reqsRes != null && reqsRes.data != null)
                ? reqsRes.data : Collections.emptyList();
        List<VerificationRequest> verifs = (verRes != null && verRes.data != null)
                ? verRes.data : Collections.emptyList();

        ImpactCalculator.AdminImpactMetrics impact = ImpactCalculator.computeAdminImpact(
                users, donations, requests, verifs, 0L, Long.MAX_VALUE, System.currentTimeMillis());

        int pendingNgos = 0;
        for (User u : users) {
            if (Constants.ROLE_NGO.equals(u.getRole()) && !u.isApproved() && !u.isNgoRejected()) {
                pendingNgos++;
            }
        }
        latestReceiversHelpedUids = impact.receiversHelpedUids;

        statsLiveData.setValue(new AdminStats(
                impact.totalRegisteredUsers,
                impact.totalIndividualDonors + impact.totalBusinessDonors,
                impact.totalIndividualDonors,
                impact.totalBusinessDonors,
                impact.activeNgos,
                pendingNgos,
                impact.totalRegisteredReceivers,
                impact.receiversHelped,
                impact.ngosHelped,
                impact.activeDonors,
                impact.activeReceivers,
                impact.suspendedUsers,
                impact.verifiedDonors,
                impact.verifiedNgos,
                impact.pendingVerificationRequests,
                impact.totalDonations,
                impact.completedDonations,
                impact.activeDonations,
                impact.expiredDonations,
                impact.urgentDonations,
                impact.expiringSoonDonations,
                impact.criticalDonations,
                impact.urgentDistributedDonations,
                impact.expiredUncollectedDonations,
                impact.pendingRequests,
                impact.receiversHelpedUids
        ));
    }

    public LiveData<Resource<String>> approveNgo(@NonNull String ngoUid) {
        return adminRepository.approveNgo(ngoUid);
    }

    public LiveData<Resource<String>> rejectNgo(@NonNull String ngoUid, @NonNull String reason) {
        return adminRepository.rejectNgo(ngoUid, reason);
    }

    public LiveData<Resource<String>> setUserBlocked(@NonNull String uid, boolean blocked) {
        return adminRepository.setUserBlocked(uid, blocked);
    }

    public LiveData<Resource<String>> deleteUser(@NonNull String uid) {
        return adminRepository.deleteUser(uid);
    }

    public LiveData<Resource<String>> cancelDonation(@NonNull String donationId) {
        return adminRepository.cancelDonation(donationId);
    }

    public LiveData<Resource<String>> deleteDonation(@NonNull String donationId) {
        return adminRepository.deleteDonation(donationId);
    }

    public LiveData<Resource<BroadcastResult>> sendBroadcast(@NonNull String title,
                                                             @NonNull String message,
                                                             @NonNull String targetGroup) {
        return adminRepository.sendBroadcast(title, message, targetGroup);
    }

    public LiveData<Resource<String>> deleteReport(@NonNull String reportId) {
        return adminRepository.deleteReport(reportId);
    }

    public LiveData<Resource<String>> approveVerificationRequest(@NonNull VerificationRequest req) {
        return adminRepository.approveVerificationRequest(req);
    }

    public LiveData<Resource<String>> rejectVerificationRequest(@NonNull VerificationRequest req,
                                                                @NonNull String reason) {
        return adminRepository.rejectVerificationRequest(req, reason);
    }

    public LiveData<Resource<String>> deleteReview(@NonNull Review review) {
        return adminRepository.deleteReviewAsAdmin(review);
    }

    public LiveData<Resource<String>> setDonorFeatured(@NonNull String uid, boolean featured) {
        return adminRepository.setDonorFeatured(uid, featured);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        if (usersListener != null) {
            usersListener.remove();
            usersListener = null;
        }
        if (donationsListener != null) {
            donationsListener.remove();
            donationsListener = null;
        }
        if (reportsListener != null) {
            reportsListener.remove();
            reportsListener = null;
        }
        if (verificationsListener != null) {
            verificationsListener.remove();
            verificationsListener = null;
        }
        if (foodRequestsListener != null) {
            foodRequestsListener.remove();
            foodRequestsListener = null;
        }
        if (reviewsListener != null) {
            reviewsListener.remove();
            reviewsListener = null;
        }
    }
}
