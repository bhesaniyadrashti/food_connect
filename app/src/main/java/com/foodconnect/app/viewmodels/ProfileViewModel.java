package com.foodconnect.app.viewmodels;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.foodconnect.app.models.User;
import com.foodconnect.app.repositories.ProfileRepository;
import com.foodconnect.app.utils.Resource;

/**
 * ViewModel for viewing/editing user profile, changing password, and submitting reports.
 */
public class ProfileViewModel extends ViewModel {

    private final ProfileRepository profileRepository;

    public ProfileViewModel() {
        this.profileRepository = new ProfileRepository();
    }

    public LiveData<Resource<User>> loadProfile() {
        return profileRepository.loadProfile();
    }

    public LiveData<Resource<User>> updateProfile(@NonNull String name,
                                                  @NonNull String phone,
                                                  @NonNull String address,
                                                  Uri newPhotoUri) {
        return profileRepository.updateProfile(name, phone, address, newPhotoUri);
    }

    public LiveData<Resource<User>> updateFullProfile(@NonNull String name,
                                                      @NonNull String phone,
                                                      @NonNull String address,
                                                      Uri newPhotoUri,
                                                      boolean isBusinessDonor,
                                                      @NonNull String businessName,
                                                      @NonNull String businessType,
                                                      @NonNull String businessAddress,
                                                      @NonNull String businessDescription) {
        return profileRepository.updateFullProfile(
                name, phone, address, newPhotoUri,
                isBusinessDonor, businessName, businessType, businessAddress, businessDescription);
    }

    public LiveData<Resource<User>> updateFullProfileWithLocation(@NonNull String name,
                                                                  @NonNull String phone,
                                                                  @NonNull String address,
                                                                  Uri newPhotoUri,
                                                                  boolean isBusinessDonor,
                                                                  @NonNull String businessName,
                                                                  @NonNull String businessType,
                                                                  @NonNull String businessAddress,
                                                                  @NonNull String businessDescription,
                                                                  double latitude,
                                                                  double longitude,
                                                                  @NonNull String city) {
        return profileRepository.updateFullProfileWithLocation(
                name, phone, address, newPhotoUri,
                isBusinessDonor, businessName, businessType, businessAddress, businessDescription,
                latitude, longitude, city);
    }

    public LiveData<Resource<String>> changePassword(@NonNull String currentPassword,
                                                   @NonNull String newPassword) {
        return profileRepository.changePassword(currentPassword, newPassword);
    }

    public LiveData<Resource<String>> submitReport(@NonNull String message) {
        return profileRepository.submitReport(message);
    }
}
