package com.foodconnect.app.viewmodels;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.foodconnect.app.models.User;
import com.foodconnect.app.repositories.AuthRepository;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.auth.FirebaseUser;

/**
 * ViewModel exposing authentication and session operations to Auth and Splash activities.
 */
public class AuthViewModel extends ViewModel {

    private final AuthRepository authRepository;

    public AuthViewModel() {
        this.authRepository = new AuthRepository();
    }

    public FirebaseUser getCurrentFirebaseUser() {
        return authRepository.getCurrentFirebaseUser();
    }

    public LiveData<Resource<User>> login(@NonNull String email, @NonNull String password) {
        return authRepository.login(email, password);
    }

    public LiveData<Resource<User>> fetchCurrentUserProfile() {
        return authRepository.fetchCurrentUserProfile();
    }

    public LiveData<Resource<String>> register(@NonNull User user,
                                             @NonNull String password,
                                             Uri certificateUri) {
        return authRepository.register(user, password, certificateUri);
    }

    public LiveData<Resource<String>> resendVerificationEmail(@NonNull String email,
                                                              @NonNull String password) {
        return authRepository.resendVerificationEmail(email, password);
    }

    public LiveData<Resource<String>> sendPasswordResetEmail(@NonNull String email) {
        return authRepository.sendPasswordResetEmail(email);
    }

    public void logout() {
        authRepository.logout();
    }
}
