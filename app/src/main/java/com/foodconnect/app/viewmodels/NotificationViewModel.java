package com.foodconnect.app.viewmodels;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.foodconnect.app.models.AppNotification;
import com.foodconnect.app.repositories.NotificationRepository;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;

/**
 * ViewModel exposing real-time notifications and read-state actions.
 */
public class NotificationViewModel extends ViewModel {

    private final NotificationRepository repository;
    private final MutableLiveData<Resource<List<AppNotification>>> notificationsLiveData =
            new MutableLiveData<>();
    private ListenerRegistration listenerRegistration;

    public NotificationViewModel() {
        this.repository = new NotificationRepository();
    }

    public LiveData<Resource<List<AppNotification>>> getNotifications() {
        if (listenerRegistration == null) {
            listenerRegistration = repository.observeMyNotifications(notificationsLiveData);
        }
        return notificationsLiveData;
    }

    public void refresh() {
        if (listenerRegistration != null) {
            listenerRegistration.remove();
            listenerRegistration = null;
        }
        listenerRegistration = repository.observeMyNotifications(notificationsLiveData);
    }

    public void markAsRead(@NonNull String notificationId) {
        repository.markAsRead(notificationId);
    }

    public void markAllAsRead(@NonNull List<AppNotification> notifications) {
        repository.markAllAsRead(notifications);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        if (listenerRegistration != null) {
            listenerRegistration.remove();
            listenerRegistration = null;
        }
    }
}
