package com.foodconnect.app.repositories;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.Review;
import com.foodconnect.app.models.User;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repository for bidirectional ratings & reviews on Completed FoodRequests.
 * Uses deterministic review document IDs (`{requestId}_{reviewerId}`) and Firestore
 * transactions to prevent duplicate reviews and self-rating.
 */
public class ReviewRepository {

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;
    private final NotificationRepository notificationRepository;

    public ReviewRepository() {
        this.firebaseAuth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
        this.notificationRepository = new NotificationRepository();
    }

    public ListenerRegistration observeReviewsForUser(@NonNull String targetUserId,
                                                      MutableLiveData<Resource<List<Review>>> target) {
        target.setValue(Resource.loading());
        return firestore.collection(Constants.COLLECTION_REVIEWS)
                .whereEqualTo("targetUserId", targetUserId)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        target.setValue(Resource.error(getFriendlyError(error)));
                        return;
                    }
                    List<Review> list = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            Review r = doc.toObject(Review.class);
                            if (r != null) {
                                r.setId(doc.getId());
                                list.add(r);
                            }
                        }
                    }
                    Collections.sort(list, (a, b) -> {
                        long ta = a.getCreatedAt() != null ? a.getCreatedAt().toDate().getTime() : 0L;
                        long tb = b.getCreatedAt() != null ? b.getCreatedAt().toDate().getTime() : 0L;
                        return Long.compare(tb, ta);
                    });
                    target.setValue(Resource.success(list));
                });
    }

    public LiveData<Resource<String>> submitReview(@NonNull String requestId,
                                                   float rating,
                                                   @NonNull String comment) {
        MutableLiveData<Resource<String>> result = new MutableLiveData<>();
        result.setValue(Resource.loading());

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            result.setValue(Resource.error("User session expired."));
            return result;
        }
        if (rating < 1f || rating > 5f) {
            result.setValue(Resource.error("Rating must be between 1 and 5 stars."));
            return result;
        }

        String reviewerUid = currentUser.getUid();
        String reviewId = requestId + "_" + reviewerUid;

        DocumentReference reqRef = firestore.collection(Constants.COLLECTION_FOOD_REQUESTS).document(requestId);
        DocumentReference reviewerRef = firestore.collection(Constants.COLLECTION_USERS).document(reviewerUid);
        DocumentReference reviewRef = firestore.collection(Constants.COLLECTION_REVIEWS).document(reviewId);

        firestore.runTransaction(transaction -> {
            DocumentSnapshot reqSnap = transaction.get(reqRef);
            DocumentSnapshot reviewerSnap = transaction.get(reviewerRef);
            DocumentSnapshot existingReviewSnap = transaction.get(reviewRef);

            FoodRequest req = reqSnap.toObject(FoodRequest.class);
            User reviewer = reviewerSnap.toObject(User.class);
            if (req == null) {
                throw new IllegalStateException("Request record not found.");
            }
            if (!Constants.REQ_STATUS_COMPLETED.equals(req.getStatus())) {
                throw new IllegalStateException("Reviews can only be submitted after completion.");
            }
            if (existingReviewSnap.exists()) {
                throw new IllegalStateException("You have already reviewed this transaction.");
            }

            boolean isDonorReviewer = reviewerUid.equals(req.getDonorId());
            boolean isRequesterReviewer = reviewerUid.equals(req.getRequesterId());
            if (!isDonorReviewer && !isRequesterReviewer) {
                throw new IllegalStateException("Only participants of this transaction can leave a review.");
            }
            if ((isDonorReviewer && req.isDonorRated()) || (isRequesterReviewer && req.isRequesterRated())) {
                throw new IllegalStateException("You have already submitted a review.");
            }

            String targetUid = isDonorReviewer ? req.getRequesterId() : req.getDonorId();
            String targetName = isDonorReviewer ? req.getRequesterName() : req.getDonorName();
            if (reviewerUid.equals(targetUid)) {
                throw new IllegalStateException("You cannot rate yourself.");
            }

            DocumentReference targetUserRef = firestore.collection(Constants.COLLECTION_USERS).document(targetUid);
            DocumentSnapshot targetSnap = transaction.get(targetUserRef);
            User targetUser = targetSnap.toObject(User.class);

            Review review = new Review();
            review.setId(reviewId);
            review.setDonationId(req.getDonationId());
            review.setRequestId(requestId);
            review.setReviewerId(reviewerUid);
            review.setReviewerName(reviewer != null ? reviewer.getDisplayIdentity() : "User");
            review.setReviewerRole(reviewer != null ? reviewer.getRole() : "");
            review.setTargetUserId(targetUid);
            review.setTargetName(targetName);
            review.setRating(rating);
            review.setComment(comment);
            review.setCreatedAt(Timestamp.now());
            transaction.set(reviewRef, review);

            transaction.update(reqRef, isDonorReviewer ? "donorRated" : "requesterRated", true);

            if (targetUser != null) {
                int oldCount = Math.max(0, targetUser.getTotalReviews());
                double oldAvg = targetUser.getAverageRating();
                int newCount = oldCount + 1;
                double newAvg = ((oldAvg * oldCount) + rating) / newCount;

                Map<String, Object> targetUpdates = new HashMap<>();
                targetUpdates.put("totalReviews", newCount);
                targetUpdates.put("averageRating", newAvg);
                transaction.update(targetUserRef, targetUpdates);
            }

            return new String[]{
                    targetUid,
                    reviewer != null ? reviewer.getDisplayIdentity() : "Someone",
                    req.getDonationId()
            };
        }).addOnSuccessListener(meta -> {
            notificationRepository.saveInAppNotification(
                    meta[0],
                    "New Rating Received",
                    meta[1] + " rated you " + rating + "★" + (comment.isEmpty() ? "." : ": \"" + comment + "\""),
                    Constants.NOTIF_TYPE_REVIEW_RECEIVED,
                    meta[2],
                    requestId,
                    "rev_" + reviewId
            );
            result.setValue(Resource.success("REVIEWED"));
        }).addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e))));

        return result;
    }

    private String getFriendlyError(Exception e) {
        if (e != null && e.getMessage() != null && !e.getMessage().isEmpty()) {
            return e.getMessage();
        }
        return "An unexpected error occurred.";
    }
}
