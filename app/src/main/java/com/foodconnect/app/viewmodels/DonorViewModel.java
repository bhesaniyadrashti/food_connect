package com.foodconnect.app.viewmodels;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.User;
import com.foodconnect.app.repositories.DonorRepository;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;

/**
 * ViewModel managing Donor donations stream, CRUD actions, NGO contact lookup, and NGO rating.
 */
public class DonorViewModel extends ViewModel {

    private final DonorRepository donorRepository;
    private final MutableLiveData<Resource<List<Donation>>> myDonationsLiveData = new MutableLiveData<>();
    private ListenerRegistration donationsListener;

    public DonorViewModel() {
        this.donorRepository = new DonorRepository();
    }

    public LiveData<Resource<List<Donation>>> getMyDonations() {
        if (donationsListener == null) {
            donationsListener = donorRepository.observeMyDonations(myDonationsLiveData);
        }
        return myDonationsLiveData;
    }

    public void refreshMyDonations() {
        if (donationsListener != null) {
            donationsListener.remove();
            donationsListener = null;
        }
        donationsListener = donorRepository.observeMyDonations(myDonationsLiveData);
    }

    public LiveData<Resource<Donation>> getDonationById(@NonNull String donationId) {
        return donorRepository.getDonationById(donationId);
    }

    public LiveData<Resource<User>> getNgoDetails(@NonNull String ngoUid) {
        return donorRepository.getNgoDetails(ngoUid);
    }

    public LiveData<Resource<String>> createDonation(@NonNull Donation donation, @Nullable Uri imageUri) {
        return donorRepository.createDonation(donation, imageUri);
    }

    public LiveData<Resource<String>> updateDonation(@NonNull Donation donation, @Nullable Uri newImageUri) {
        return donorRepository.updateDonation(donation, newImageUri);
    }

    public LiveData<Resource<String>> deleteDonation(@NonNull String donationId) {
        return donorRepository.deleteDonation(donationId);
    }

    public LiveData<Resource<String>> rateNgo(@NonNull String donationId, float rating, @NonNull String review) {
        return donorRepository.rateNgo(donationId, rating, review);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        if (donationsListener != null) {
            donationsListener.remove();
            donationsListener = null;
        }
    }
}
