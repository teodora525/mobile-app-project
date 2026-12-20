package com.example.recipeapp.core.notification;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.concurrent.TimeUnit;

/**
 * Zakazuje sistemske podsetnike za:
 * - istek roka namirnice (7 dana pre isteka, ili 10s u Demo režimu)
 * - planiranu kupovinu (u zakazano vreme, ili 10s u Demo režimu)
 * Svaka notifikacija se šalje kao Android sistemska i čuva u Room + Firestore za Studenta 3.
 */
public class ReminderWorker extends Worker {
    public static final String KEY_USER_ID = "user_id";
    public static final String KEY_TYPE = "type";
    public static final String KEY_TITLE = "title";
    public static final String KEY_MESSAGE = "message";
    public static final String KEY_REF_ID = "ref_id";

    public ReminderWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    public static void schedule(
            Context context,
            String uniqueTag,
            long delayMillis,
            @Nullable String userId,
            String type,
            String title,
            String message,
            @Nullable String referenceId
    ) {
        Data data = new Data.Builder()
                .putString(KEY_USER_ID, userId)
                .putString(KEY_TYPE, type)
                .putString(KEY_TITLE, title)
                .putString(KEY_MESSAGE, message)
                .putString(KEY_REF_ID, referenceId)
                .build();

        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(ReminderWorker.class)
                .setInitialDelay(Math.max(delayMillis, 2_000L), TimeUnit.MILLISECONDS)
                .setInputData(data)
                .build();

        WorkManager.getInstance(context.getApplicationContext())
                .enqueueUniqueWork(uniqueTag, ExistingWorkPolicy.REPLACE, request);
    }

    @NonNull
    @Override
    public Result doWork() {
        String userId = getInputData().getString(KEY_USER_ID);
        String type = getInputData().getString(KEY_TYPE);
        String title = getInputData().getString(KEY_TITLE);
        String message = getInputData().getString(KEY_MESSAGE);
        String refId = getInputData().getString(KEY_REF_ID);

        if (title == null) title = "Podsetnik";
        if (message == null) message = "";
        if (type == null) type = NotificationHelper.TYPE_EXPIRY_REMINDER;

        NotificationHelper.sendAndPersist(
                getApplicationContext(),
                userId,
                NotificationHelper.CHANNEL_REMINDERS,
                type,
                title,
                message,
                refId,
                false
        );
        return Result.success();
    }
}
