package com.foodconnect.app.services;

import android.annotation.SuppressLint;
import android.app.PendingIntent;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.foodconnect.app.R;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.NotificationHelper;
import com.foodconnect.app.utils.PermissionUtil;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;

/**
 * Firebase Cloud Messaging service that syncs refreshed FCM tokens and displays
 * deep-linked push notifications using the FoodConnect notification channel.
 */
public class FoodConnectMessagingService extends FirebaseMessagingService {

    @Override
    public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null && !token.isEmpty()) {
            FirebaseFirestore.getInstance()
                    .collection(Constants.COLLECTION_USERS)
                    .document(user.getUid())
                    .update("fcmToken", token);
        }
    }

    @SuppressLint("MissingPermission")
    @Override
    public void onMessageReceived(@NonNull RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);

        Map<String, String> data = remoteMessage.getData();
        String title = data.get("title");
        String body = data.get("body");
        String type = data.get("type");
        String donationId = data.get("donationId");

        if (remoteMessage.getNotification() != null) {
            if (title == null || title.isEmpty()) {
                title = remoteMessage.getNotification().getTitle();
            }
            if (body == null || body.isEmpty()) {
                body = remoteMessage.getNotification().getBody();
            }
        }

        if (title == null || title.isEmpty()) {
            title = getString(R.string.app_name);
        }
        if (body == null) {
            body = "";
        }

        NotificationHelper.ensureNotificationChannel(this);

        int requestCode = (int) (System.currentTimeMillis() & 0x7FFFFFFF);
        PendingIntent pendingIntent = NotificationHelper.buildDeepLinkPendingIntent(
                this, type, donationId, requestCode);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, Constants.CHANNEL_ID_GENERAL)
                .setSmallIcon(R.drawable.ic_notifications)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        if (PermissionUtil.hasNotificationPermission(this)) {
            NotificationManagerCompat.from(this).notify(requestCode, builder.build());
        }
    }
}
