package com.foodconnect.app.viewmodels;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.foodconnect.app.models.AdminStats;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.Report;
import com.foodconnect.app.models.User;
import com.foodconnect.app.repositories.AdminRepository;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared ViewModel for Admin dashboard screens: exposes real-time users, donations,
 * reports, live platform statistics, and management mutations.
 */
public class AdminViewModel extends ViewModel {

    private final AdminRepository adminRepository;
    private final MutableLiveData<Resource<List<User>>> usersLiveData = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<Donation>>> donationsLiveData = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<Report>>> reportsLiveData = new MutableLiveData<>();
    private final MutableLiveData<Map<String, User>> userMapLiveData = new MutableLiveData<>(new HashMap<>());
    private final MediatorLiveData<AdminStats> statsLiveData = new MediatorLiveData<>();

    private ListenerRegistration usersListener;
    private ListenerRegistration donationsListener;
    private ListenerRegistration reportsListener;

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
        return statsLiveData;
    }

    public LiveData<Map<String, User>> getUserMap() {
        getAllUsers();
        return userMapLiveData;
    }

    private void recomputeStats() {
        Resource<List<User>> usersRes = usersLiveData.getValue();
        Resource<List<Donation>> donationsRes = donationsLiveData.getValue();

        List<User> users = (usersRes != null && usersRes.data != null)
                ? usersRes.data : Collections.emptyList();
        List<Donation> donations = (donationsRes != null && donationsRes.data != null)
                ? donationsRes.data : Collections.emptyList();

        int totalUsers = users.size();
        int donors = 0;
        int approvedNgos = 0;
        int pendingNgos = 0;

        for (User u : users) {
            if (Constants.ROLE_DONOR.equals(u.getRole())) {
                donors++;
            } else if (Constants.ROLE_NGO.equals(u.getRole())) {
                if (u.isApproved()) {
                    approvedNgos++;
                } else if (!u.isNgoRejected()) {
                    pendingNgos++;
                }
            }
        }

        int totalDonations = donations.size();
        int completedDonations = 0;
        int pendingDonations = 0;
        for (Donation d : donations) {
            String status = d.getStatus();
            if (Constants.STATUS_COMPLETED.equals(status)) {
                completedDonations++;
            } else if (Constants.STATUS_AVAILABLE.equals(status)
                    || Constants.STATUS_ACCEPTED.equals(status)
                    || Constants.STATUS_PICKED_UP.equals(status)) {
                pendingDonations++;
            }
        }

        statsLiveData.setValue(new AdminStats(
                totalUsers,
                donors,
                approvedNgos,
                pendingNgos,
                totalDonations,
                completedDonations,
                pendingDonations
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

    public LiveData<Resource<String>> sendBroadcast(@NonNull String title,
                                                    @NonNull String message,
                                                    @NonNull String targetGroup) {
        return adminRepository.sendBroadcast(title, message, targetGroup);
    }

    public LiveData<Resource<String>> deleteReport(@NonNull String reportId) {
        return adminRepository.deleteReport(reportId);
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
    }
}
