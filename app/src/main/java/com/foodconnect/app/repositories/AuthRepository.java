package com.foodconnect.app.repositories;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.ImageFileUtil;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessaging;

/**
 * Repository handling Firebase Authentication, Firestore user profile creation/retrieval,
 * NGO certificate encoding into Firestore, and email verification.
 */
public class AuthRepository {

    public static final String ERR_EMAIL_NOT_VERIFIED = "ERR_EMAIL_NOT_VERIFIED";
    public static final String ERR_PROFILE_MISSING = "ERR_PROFILE_MISSING";

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;

    public AuthRepository() {
        this.firebaseAuth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
    }

    public FirebaseUser getCurrentFirebaseUser() {
        return firebaseAuth.getCurrentUser();
    }

    /**
     * Authenticates user, enforces email verification, and loads their Firestore profile.
     */
    public LiveData<Resource<User>> login(@NonNull String email, @NonNull String password) {
        MutableLiveData<Resource<User>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        firebaseAuth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser firebaseUser = authResult.getUser();
                    if (firebaseUser == null) {
                        result.setValue(Resource.error("Authentication failed."));
                        return;
                    }
                    firebaseUser.reload().addOnCompleteListener(reloadTask -> {
                        if (!firebaseUser.isEmailVerified()) {
                            firebaseAuth.signOut();
                            result.setValue(Resource.error(ERR_EMAIL_NOT_VERIFIED));
                            return;
                        }
                        fetchUserAndRefreshToken(firebaseUser.getUid(), result);
                    });
                })
                .addOnFailureListener(e ->
                        result.setValue(Resource.error(getFriendlyError(e)))
                );

        return result;
    }

    /**
     * Fetches the currently signed-in user's latest verification state and Firestore profile.
     */
    public LiveData<Resource<User>> fetchCurrentUserProfile() {
        MutableLiveData<Resource<User>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser firebaseUser = firebaseAuth.getCurrentUser();
        if (firebaseUser == null) {
            result.setValue(Resource.error("No active session."));
            return result;
        }

        firebaseUser.reload().addOnSuccessListener(unused -> {
            if (!firebaseUser.isEmailVerified()) {
                firebaseAuth.signOut();
                result.setValue(Resource.error(ERR_EMAIL_NOT_VERIFIED));
                return;
            }
            fetchUserAndRefreshToken(firebaseUser.getUid(), result);
        }).addOnFailureListener(e ->
                // If reload fails (e.g., transient error), still attempt profile fetch if already verified
                fetchUserAndRefreshToken(firebaseUser.getUid(), result)
        );

        return result;
    }

    private void fetchUserAndRefreshToken(String uid, MutableLiveData<Resource<User>> result) {
        firestore.collection(Constants.COLLECTION_USERS)
                .document(uid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    User user = snapshot.toObject(User.class);
                    if (user == null) {
                        firebaseAuth.signOut();
                        result.setValue(Resource.error(ERR_PROFILE_MISSING));
                        return;
                    }
                    user.setUid(uid);
                    updateFcmTokenQuietly(uid);
                    result.setValue(Resource.success(user));
                })
                .addOnFailureListener(e ->
                        result.setValue(Resource.error(getFriendlyError(e)))
                );
    }

    private void updateFcmTokenQuietly(String uid) {
        FirebaseMessaging.getInstance().getToken()
                .addOnSuccessListener(token -> {
                    if (token != null && !token.isEmpty()) {
                        firestore.collection(Constants.COLLECTION_USERS)
                                .document(uid)
                                .update("fcmToken", token);
                    }
                });
    }

    /**
     * Registers a new Donor or NGO user.
     * For NGOs, uploads the registration certificate image before saving the Firestore document.
     * Sends a verification email and signs out so the user must verify before logging in.
     */
    public LiveData<Resource<String>> register(@NonNull User user,
                                             @NonNull String password,
                                             Uri certificateUri) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        firebaseAuth.createUserWithEmailAndPassword(user.getEmail(), password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser firebaseUser = authResult.getUser();
                    if (firebaseUser == null) {
                        result.setValue(Resource.error("Registration failed."));
                        return;
                    }
                    String uid = firebaseUser.getUid();
                    user.setUid(uid);
                    user.setCreatedAt(Timestamp.now());
                    user.setBlocked(false);

                    if (Constants.ROLE_NGO.equals(user.getRole())) {
                        user.setApproved(false);
                        uploadCertificateThenSaveUser(firebaseUser, user, certificateUri, result);
                    } else {
                        user.setApproved(true);
                        user.setRegNo("");
                        user.setCertificateUrl("");
                        saveUserAndSendVerification(firebaseUser, user, result);
                    }
                })
                .addOnFailureListener(e ->
                        result.setValue(Resource.error(getFriendlyError(e)))
                );

        return result;
    }

    private void uploadCertificateThenSaveUser(FirebaseUser firebaseUser,
                                               User user,
                                               Uri certificateUri,
                                               MutableLiveData<Resource<String>> result) {
        if (certificateUri == null) {
            rollbackAuthUser(firebaseUser);
            result.setValue(Resource.error("NGO certificate image is required."));
            return;
        }

        ImageFileUtil.encodeUriToDataUriAsync(certificateUri, new ImageFileUtil.ImageEncodeCallback() {
            @Override
            public void onEncoded(String dataUri) {
                user.setCertificateUrl(dataUri);
                saveUserAndSendVerification(firebaseUser, user, result);
            }

            @Override
            public void onError(String message) {
                rollbackAuthUser(firebaseUser);
                result.setValue(Resource.error("Certificate processing failed: " + message));
            }
        });
    }

    private void saveUserAndSendVerification(FirebaseUser firebaseUser,
                                             User user,
                                             MutableLiveData<Resource<String>> result) {
        firestore.collection(Constants.COLLECTION_USERS)
                .document(user.getUid())
                .set(user)
                .addOnSuccessListener(unused ->
                        firebaseUser.sendEmailVerification()
                                .addOnCompleteListener(emailTask -> {
                                    firebaseAuth.signOut();
                                    if (emailTask.isSuccessful()) {
                                        result.setValue(Resource.success("VERIFICATION_SENT"));
                                    } else {
                                        result.setValue(Resource.error(
                                                "Account created, but verification email failed to send. Try resending from Login."
                                        ));
                                    }
                                })
                )
                .addOnFailureListener(e -> {
                    rollbackAuthUser(firebaseUser);
                    result.setValue(Resource.error("Failed to save profile: " + getFriendlyError(e)));
                });
    }

    private void rollbackAuthUser(FirebaseUser firebaseUser) {
        firebaseUser.delete();
        firebaseAuth.signOut();
    }

    /**
     * Temporarily signs in to resend the email verification link, then signs out.
     */
    public LiveData<Resource<String>> resendVerificationEmail(@NonNull String email,
                                                              @NonNull String password) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        firebaseAuth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser user = authResult.getUser();
                    if (user == null) {
                        result.setValue(Resource.error("Unable to resend verification email."));
                        return;
                    }
                    user.sendEmailVerification()
                            .addOnSuccessListener(unused -> {
                                firebaseAuth.signOut();
                                result.setValue(Resource.success("SENT"));
                            })
                            .addOnFailureListener(e -> {
                                firebaseAuth.signOut();
                                result.setValue(Resource.error(getFriendlyError(e)));
                            });
                })
                .addOnFailureListener(e ->
                        result.setValue(Resource.error(getFriendlyError(e)))
                );

        return result;
    }

    /**
     * Sends a Firebase password reset email.
     */
    public LiveData<Resource<String>> sendPasswordResetEmail(@NonNull String email) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        firebaseAuth.sendPasswordResetEmail(email)
                .addOnSuccessListener(unused -> result.setValue(Resource.success("SENT")))
                .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    public void logout() {
        firebaseAuth.signOut();
    }

    private String getFriendlyError(Exception e) {
        if (e != null && e.getMessage() != null && !e.getMessage().isEmpty()) {
            return e.getMessage();
        }
        return "An unexpected error occurred.";
    }
}
