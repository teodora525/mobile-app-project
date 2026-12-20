package com.example.recipeapp.data.repository;

import android.content.Context;
import android.text.TextUtils;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.recipeapp.core.config.DemoConfig;
import com.example.recipeapp.core.notification.NotificationHelper;
import com.example.recipeapp.core.notification.ReminderWorker;
import com.example.recipeapp.core.sync.PantrySyncWorker;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.local.AppDatabase;
import com.example.recipeapp.data.local.dao.PantryDao;
import com.example.recipeapp.data.local.entity.PantryItemEntity;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Offline-first repozitorijum za listu korisnikovih namirnica (tačke 10 i 10.1):
 * - Room (SQLite) je primarni izvor istine (radi potpuno bez interneta).
 * - Svaka izmena zakazuje PantrySyncWorker (sinhronizacija sa Firestore-om kad dođe internet).
 * - Duplikati sa istim bar-kodom automatski uvećavaju količinu postojeće stavke.
 * - Datum isteka roka zakazuje notifikaciju 7 dana ranije (ili 10s u Demo režimu).
 */
public class PantryRepository {

    public LiveData<List<PantryItemEntity>> observeItems(Context context, String userId) {
        return AppDatabase.getInstance(context).pantryDao().observeActiveForUser(userId);
    }

    public void getItemsSyncAsync(Context context, String userId, ResultCallback<List<PantryItemEntity>> callback) {
        AppDatabase.IO_EXECUTOR.execute(() -> {
            List<PantryItemEntity> list = AppDatabase.getInstance(context)
                    .pantryDao().getActiveForUserSync(userId);
            callback.onSuccess(list);
        });
    }

    /**
     * Čuva ili ažurira namirnicu lokalno u Room bazi.
     * Ako je isNewItem == true i isti bar-kod već postoji u spisku, uvećava količinu postojeće stavke!
     */
    public void saveItem(Context context, PantryItemEntity item, boolean isNewItem,
                         @Nullable ResultCallback<Boolean> callback) {
        AppDatabase.IO_EXECUTOR.execute(() -> {
            PantryDao dao = AppDatabase.getInstance(context).pantryDao();
            boolean mergedByBarcode = false;

            if (isNewItem && !TextUtils.isEmpty(item.barcode)) {
                PantryItemEntity existing = dao.findByBarcodeSync(item.userId, item.barcode.trim());
                if (existing != null) {
                    double prevQty = existing.quantity != null ? existing.quantity : 1.0;
                    double addQty = item.quantity != null ? item.quantity : 1.0;
                    existing.quantity = prevQty + addQty;
                    if (item.expiryDateMillis != null) {
                        existing.expiryDateMillis = item.expiryDateMillis;
                    }
                    if (!TextUtils.isEmpty(item.brand)) {
                        existing.brand = item.brand;
                    }
                    existing.lastModifiedAt = System.currentTimeMillis();
                    existing.syncStatus = PantryItemEntity.SYNC_PENDING_UPSERT;
                    dao.upsert(existing);
                    scheduleExpiryReminderIfNeeded(context, existing);
                    PantrySyncWorker.enqueue(context, existing.userId);
                    mergedByBarcode = true;
                }
            }

            if (!mergedByBarcode) {
                if (TextUtils.isEmpty(item.id)) {
                    item.id = UUID.randomUUID().toString();
                }
                item.lastModifiedAt = System.currentTimeMillis();
                item.syncStatus = PantryItemEntity.SYNC_PENDING_UPSERT;
                dao.upsert(item);
                scheduleExpiryReminderIfNeeded(context, item);
                PantrySyncWorker.enqueue(context, item.userId);
            }

            if (callback != null) {
                callback.onSuccess(mergedByBarcode);
            }
        });
    }

    public void deleteItem(Context context, PantryItemEntity item) {
        AppDatabase.IO_EXECUTOR.execute(() -> {
            PantryDao dao = AppDatabase.getInstance(context).pantryDao();
            if ("local_guest".equals(item.userId)) {
                dao.hardDelete(item.id);
            } else {
                item.syncStatus = PantryItemEntity.SYNC_PENDING_DELETE;
                item.lastModifiedAt = System.currentTimeMillis();
                dao.upsert(item);
                PantrySyncWorker.enqueue(context, item.userId);
            }
        });
    }

    public void triggerSync(Context context, String userId) {
        PantrySyncWorker.enqueue(context, userId);
    }

    private void scheduleExpiryReminderIfNeeded(Context context, PantryItemEntity item) {
        if (item.expiryDateMillis == null || item.expiryDateMillis <= 0L) return;
        long delay = DemoConfig.expiryReminderDelayMillis(context, item.expiryDateMillis);
        SimpleDateFormat df = new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());
        String expiryLabel = df.format(new Date(item.expiryDateMillis));

        ReminderWorker.schedule(
                context,
                "expiry_reminder_" + item.id,
                delay,
                "local_guest".equals(item.userId) ? null : item.userId,
                NotificationHelper.TYPE_EXPIRY_REMINDER,
                "Uskoro ističe rok namirnice",
                item.ingredientName + " — rok trajanja ističe " + expiryLabel + ".",
                item.id
        );
    }
}
