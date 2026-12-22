package com.foodconnect.app.viewmodels;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.repositories.FoodRequestRepository;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;

/**
 * ViewModel exposing real-time food requests and atomic quantity reservation/pickup mutations.
 */
public class FoodRequestViewModel extends ViewModel {

    private final FoodRequestRepository repository;
    private final MutableLiveData<Resource<List<FoodRequest>>> mySubmittedRequestsLiveData = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<FoodRequest>>> donorIncomingRequestsLiveData = new MutableLiveData<>();
    private final MutableLiveData<Resource<List<FoodRequest>>> donationRequestsLiveData = new MutableLiveData<>();

    private ListenerRegistration myRequestsListener;
    private ListenerRegistration donorRequestsListener;
    private ListenerRegistration donationRequestsListener;
    private String observedDonationId;

    public FoodRequestViewModel() {
        this.repository = new FoodRequestRepository();
    }

    public LiveData<Resource<List<FoodRequest>>> getMySubmittedRequests() {
        if (myRequestsListener == null) {
            myRequestsListener = repository.observeMySubmittedRequests(mySubmittedRequestsLiveData);
        }
        return mySubmittedRequestsLiveData;
    }

    public void refreshMySubmittedRequests() {
        if (myRequestsListener != null) {
            myRequestsListener.remove();
            myRequestsListener = null;
        }
        myRequestsListener = repository.observeMySubmittedRequests(mySubmittedRequestsLiveData);
    }

    public LiveData<Resource<List<FoodRequest>>> getDonorIncomingRequests() {
        if (donorRequestsListener == null) {
            donorRequestsListener = repository.observeIncomingRequestsForDonor(donorIncomingRequestsLiveData);
        }
        return donorIncomingRequestsLiveData;
    }

    public LiveData<Resource<List<FoodRequest>>> getRequestsForDonation(@NonNull String donationId) {
        if (!donationId.equals(observedDonationId) || donationRequestsListener == null) {
            if (donationRequestsListener != null) {
                donationRequestsListener.remove();
            }
            observedDonationId = donationId;
            donationRequestsListener = repository.observeRequestsForDonation(donationId, donationRequestsLiveData);
        }
        return donationRequestsLiveData;
    }

    public LiveData<Resource<String>> submitFoodRequest(@NonNull String donationId,
                                                        int requestedQuantity,
                                                        @NonNull String message) {
        return repository.submitFoodRequest(donationId, requestedQuantity, message);
    }

    public LiveData<Resource<String>> acceptFoodRequest(@NonNull String requestId) {
        return repository.acceptFoodRequest(requestId);
    }

    public LiveData<Resource<String>> rejectFoodRequest(@NonNull String requestId) {
        return repository.rejectFoodRequest(requestId);
    }

    public LiveData<Resource<String>> schedulePickup(@NonNull String requestId,
                                                     @NonNull Timestamp pickupDateTime,
                                                     @NonNull String pickupSlotText) {
        return repository.schedulePickup(requestId, pickupDateTime, pickupSlotText);
    }

    public LiveData<Resource<String>> markRequestPickedUp(@NonNull String requestId) {
        return repository.markRequestPickedUp(requestId);
    }

    public LiveData<Resource<String>> markHandedOver(@NonNull String requestId) {
        return repository.markHandedOver(requestId);
    }

    public LiveData<Resource<String>> confirmReceipt(@NonNull String requestId, int actualReceivedQty) {
        return repository.confirmReceipt(requestId, actualReceivedQty);
    }

    public LiveData<Resource<String>> markRequestCompleted(@NonNull String requestId) {
        return repository.markRequestCompleted(requestId);
    }

    public LiveData<Resource<String>> cancelFoodRequest(@NonNull String requestId) {
        return repository.cancelFoodRequest(requestId);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        if (myRequestsListener != null) {
            myRequestsListener.remove();
        }
        if (donorRequestsListener != null) {
            donorRequestsListener.remove();
        }
        if (donationRequestsListener != null) {
            donationRequestsListener.remove();
        }
    }
}
