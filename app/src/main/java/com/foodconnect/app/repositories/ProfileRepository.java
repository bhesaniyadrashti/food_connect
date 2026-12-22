package com.foodconnect.app.repositories;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.foodconnect.app.models.Report;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.ImageFileUtil;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

/**
 * Repository handling user profile fetch/update, Firestore profile photo encoding,
 * password change with re-authentication, and report/complaint submission.
 */
public class ProfileRepository {

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;

    public ProfileRepository() {
        this.firebaseAuth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
    }

    public LiveData<Resource<User>> loadProfile() {
        MutableLiveData<Resource<User>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser firebaseUser = firebaseAuth.getCurrentUser();
        if (firebaseUser == null) {
            result.setValue(Resource.error("User session expired. Please sign in again."));
            return result;
        }

        String uid = firebaseUser.getUid();
        firestore.collection(Constants.COLLECTION_USERS)
                .document(uid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    User user = snapshot.toObject(User.class);
                    if (user == null) {
                        result.setValue(Resource.error("Profile not found."));
                        return;
                    }
                    user.setUid(uid);
                    result.setValue(Resource.success(user));
                })
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public LiveData<Resource<User>> updateProfile(@NonNull String name,
                                                  @NonNull String phone,
                                                  @NonNull String address,
                                                  Uri newPhotoUri) {
        return updateFullProfile(name, phone, address, newPhotoUri,
                false, "", "", "", "");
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
        return updateFullProfileWithLocation(name, phone, address, newPhotoUri,
                isBusinessDonor, businessName, businessType, businessAddress, businessDescription,
                0.0, 0.0, "");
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
        MutableLiveData<Resource<User>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser firebaseUser = firebaseAuth.getCurrentUser();
        if (firebaseUser == null) {
            result.setValue(Resource.error("User session expired. Please sign in again."));
            return result;
        }

        String uid = firebaseUser.getUid();
        if (newPhotoUri != null) {
            ImageFileUtil.encodeUriToDataUriAsync(newPhotoUri, new ImageFileUtil.ImageEncodeCallback() {
                @Override
                public void onEncoded(String dataUri) {
                    updateUserDocument(uid, name, phone, address, dataUri,
                            isBusinessDonor, businessName, businessType, businessAddress, businessDescription,
                            latitude, longitude, city, result);
                }

                @Override
                public void onError(String message) {
                    result.setValue(Resource.error("Photo processing failed: " + message));
                }
            });
        } else {
            updateUserDocument(uid, name, phone, address, null,
                    isBusinessDonor, businessName, businessType, businessAddress, businessDescription,
                    latitude, longitude, city, result);
        }

        return result;
    }

    private void updateUserDocument(String uid,
                                    String name,
                                    String phone,
                                    String address,
                                    String photoUrl,
                                    boolean isBusinessDonor,
                                    String businessName,
                                    String businessType,
                                    String businessAddress,
                                    String businessDescription,
                                    double latitude,
                                    double longitude,
                                    String city,
                                    MutableLiveData<Resource<User>> result) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("name", name);
        updates.put("phone", phone);
        updates.put("address", address);
        if (latitude != 0.0 || longitude != 0.0) {
            updates.put("latitude", latitude);
            updates.put("longitude", longitude);
        }
        if (city != null && !city.isEmpty()) {
            updates.put("city", city);
        }
        if (photoUrl != null) {
            updates.put("photoUrl", photoUrl);
            if (isBusinessDonor) {
                updates.put("businessLogoUrl", photoUrl);
            }
        }
        if (isBusinessDonor) {
            updates.put("businessName", businessName);
            updates.put("businessType", businessType);
            updates.put("businessAddress", businessAddress);
            updates.put("businessDescription", businessDescription);
            if (!businessAddress.isEmpty() && address.isEmpty()) {
                updates.put("address", businessAddress);
            }
        }

        DocumentReference userDoc = firestore.collection(Constants.COLLECTION_USERS).document(uid);
        userDoc.update(updates)
                .addOnSuccessListener(unused ->
                        userDoc.get()
                                .addOnSuccessListener(snapshot -> {
                                    User updated = snapshot.toObject(User.class);
                                    if (updated != null) {
                                        updated.setUid(uid);
                                        result.setValue(Resource.success(updated));
                                    } else {
                                        result.setValue(Resource.error("Updated profile could not be reloaded."));
                                    }
                                })
                                .addOnFailureListener(e ->
                                        result.setValue(Resource.error(getFriendlyError(e))))
                )
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));
    }

    public LiveData<Resource<String>> changePassword(@NonNull String currentPassword,
                                                   @NonNull String newPassword) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser firebaseUser = firebaseAuth.getCurrentUser();
        if (firebaseUser == null || firebaseUser.getEmail() == null) {
            result.setValue(Resource.error("User session expired. Please sign in again."));
            return result;
        }

        AuthCredential credential = EmailAuthProvider.getCredential(
                firebaseUser.getEmail(), currentPassword);

        firebaseUser.reauthenticate(credential)
                .addOnSuccessListener(unused ->
                        firebaseUser.updatePassword(newPassword)
                                .addOnSuccessListener(u -> result.setValue(Resource.success("UPDATED")))
                                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))))
                )
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public LiveData<Resource<String>> submitReport(@NonNull String message) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser firebaseUser = firebaseAuth.getCurrentUser();
        if (firebaseUser == null) {
            result.setValue(Resource.error("User session expired. Please sign in again."));
            return result;
        }

        DocumentReference docRef = firestore.collection(Constants.COLLECTION_REPORTS).document();
        Report report = new Report(docRef.getId(), firebaseUser.getUid(), message, Timestamp.now());
        docRef.set(report)
                .addOnSuccessListener(unused -> result.setValue(Resource.success("SUBMITTED")))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    private String getFriendlyError(Exception e) {
        if (e != null && e.getMessage() != null && !e.getMessage().isEmpty()) {
            return e.getMessage();
        }
        return "An unexpected error occurred.";
    }
}
