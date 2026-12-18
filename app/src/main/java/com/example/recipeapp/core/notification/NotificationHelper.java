package com.example.recipeapp.core.notification;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.RingtoneManager;
import android.os.Build;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.recipeapp.R;
import com.example.recipeapp.core.util.FirebaseGuard;
import com.example.recipeapp.data.local.AppDatabase;
import com.example.recipeapp.data.local.entity.LocalNotificationEntity;
import com.example.recipeapp.data.remote.firebase.FirestoreCollections;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Centralna klasa za slanje Android sistemskih notifikacija i njihovo upisivanje
 * u Room i Firestore kolekciju "notifications" (kako bi ih Student 3 prikazao).
 */
public final class NotificationHelper {
    public static final String CHANNEL_TIMERS = "channel_cooking_timers";
    public static final String CHANNEL_REMINDERS = "channel_reminders";
    public static final String CHANNEL_MODERATION = "channel_moderation";

    public static final String TYPE_COOKING_TIMER = "COOKING_TIMER";
    public static final String TYPE_EXPIRY_REMINDER = "EXPIRY_REMINDER";
    public static final String TYPE_SHOPPING_REMINDER = "SHOPPING_REMINDER";
    public static final String TYPE_REPORT_DECISION = "REPORT_DECISION";

    private NotificationHelper() {
    }

    public static void createChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;

        NotificationChannel timerChannel = new NotificationChannel(
                CHANNEL_TIMERS,
                "Tajmeri u režimu kuvanja",
                NotificationManager.IMPORTANCE_HIGH
        );
        timerChannel.setDescription("Obaveštenja po isteku tajmera koraka pripreme.");
        timerChannel.enableVibration(true);
        manager.createNotificationChannel(timerChannel);

        NotificationChannel reminderChannel = new NotificationChannel(
                CHANNEL_REMINDERS,
                "Podsetnici za namirnice i kupovinu",
                NotificationManager.IMPORTANCE_DEFAULT
        );
        reminderChannel.setDescription("Podsetnici za istek roka namirnica i planirane kupovine.");
        manager.createNotificationChannel(reminderChannel);

        NotificationChannel moderationChannel = new NotificationChannel(
                CHANNEL_MODERATION,
                "Obaveštenja o prijavama",
                NotificationManager.IMPORTANCE_DEFAULT
        );
        moderationChannel.setDescription("Odluke administratora o prijavljenom sadržaju.");
        manager.createNotificationChannel(moderationChannel);
    }

    /**
     * Prikazuje sistemsku notifikaciju i upisuje je u lokalnu (Room) i udaljenu (Firestore) bazu.
     */
    public static void sendAndPersist(
            Context context,
            @Nullable String targetUserId,
            String channelId,
            String type,
            String title,
            String message,
            @Nullable String referenceId,
            boolean withAlarmSound
    ) {
        String notificationId = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();

        // 1. Upis u Room
        if (targetUserId != null && !targetUserId.isEmpty()) {
            LocalNotificationEntity entity = new LocalNotificationEntity();
            entity.id = notificationId;
            entity.userId = targetUserId;
            entity.title = title;
            entity.message = message;
            entity.type = type;
            entity.referenceId = referenceId;
            entity.isRead = false;
            entity.createdAt = now;
            AppDatabase.IO_EXECUTOR.execute(() ->
                    AppDatabase.getInstance(context).localNotificationDao().upsert(entity)
            );

            // 2. Upis u Firestore za Studenta 3
            FirebaseFirestore db = FirebaseGuard.getFirestore();
            if (db != null) {
                Map<String, Object> map = new HashMap<>();
                map.put("id", notificationId);
                map.put("userId", targetUserId);
                map.put("title", title);
                map.put("message", message);
                map.put("type", type);
                map.put("referenceId", referenceId);
                map.put("isRead", false);
                map.put("createdAt", now);
                db.collection(FirestoreCollections.NOTIFICATIONS)
                        .document(notificationId)
                        .set(map);
            }
        }

        // 3. Prikaz Android sistemske notifikacije
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .setPriority(withAlarmSound ? NotificationCompat.PRIORITY_HIGH : NotificationCompat.PRIORITY_DEFAULT);

        if (withAlarmSound) {
            builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM));
        }

        NotificationManagerCompat.from(context).notify(notificationId.hashCode(), builder.build());
    }
}
