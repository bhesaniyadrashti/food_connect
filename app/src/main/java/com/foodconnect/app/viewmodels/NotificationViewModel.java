package com.foodconnect.app.viewmodels;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.foodconnect.app.models.AppNotification;
import com.foodconnect.app.repositories.NotificationRepository;
import com.foodconnect.app.utils.Resource;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;

/**
 * ViewModel exposing real-time notifications, unread counts, and read-state actions.
 */
public class NotificationViewModel extends ViewModel {

    private final NotificationRepository repository;
    private final MutableLiveData<Resource<List<AppNotification>>> notificationsLiveData =
            new MutableLiveData<>();
    private final MediatorLiveData<Integer> unreadCountLiveData = new MediatorLiveData<>();
    private ListenerRegistration listenerRegistration;

    public NotificationViewModel() {
        this.repository = new NotificationRepository();
        unreadCountLiveData.setValue(0);
        unreadCountLiveData.addSource(notificationsLiveData, res -> {
            if (res != null && res.status == Resource.Status.SUCCESS && res.data != null) {
                int count = 0;
                for (AppNotification n : res.data) {
                    if (!n.isRead()) {
                        count++;
                    }
                }
                unreadCountLiveData.setValue(count);
            }
        });
    }

    public LiveData<Resource<List<AppNotification>>> getNotifications() {
        if (listenerRegistration == null) {
            listenerRegistration = repository.observeMyNotifications(notificationsLiveData);
        }
        return notificationsLiveData;
    }

    public LiveData<Integer> getUnreadCount() {
        getNotifications();
        return unreadCountLiveData;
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
