package com.example.recipeapp.core.sync;

import android.content.Context;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.example.recipeapp.core.util.FirebaseGuard;
import com.example.recipeapp.data.local.AppDatabase;
import com.example.recipeapp.data.local.dao.PantryDao;
import com.example.recipeapp.data.local.entity.PantryItemEntity;
import com.example.recipeapp.data.remote.firebase.FirestoreCollections;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Offline-first sinhronizacija evidencije korisnikovih namirnica između Room (SQLite) i Firestore (tačka 10).
 * Čim se ponovo uspostavi internet veza, WorkManager automatski šalje lokalne izmene i povlači udaljene.
 */
public class PantrySyncWorker extends Worker {
    public static final String KEY_USER_ID = "user_id";
    private static final String UNIQUE_WORK_NAME = "pantry_offline_sync";

    public PantrySyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    public static void enqueue(Context context, String userId) {
        if (TextUtils.isEmpty(userId) || "local_guest".equals(userId)) return;

        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        Data input = new Data.Builder()
                .putString(KEY_USER_ID, userId)
                .build();

        OneTimeWorkRequest req = new OneTimeWorkRequest.Builder(PantrySyncWorker.class)
                .setConstraints(constraints)
                .setInputData(input)
                .build();

        WorkManager.getInstance(context.getApplicationContext())
                .enqueueUniqueWork(UNIQUE_WORK_NAME + "_" + userId, ExistingWorkPolicy.REPLACE, req);
    }

    @NonNull
    @Override
    public Result doWork() {
        String userId = getInputData().getString(KEY_USER_ID);
        if (TextUtils.isEmpty(userId) || "local_guest".equals(userId)) {
            return Result.success();
        }
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            return Result.success();
        }

        PantryDao dao = AppDatabase.getInstance(getApplicationContext()).pantryDao();
        CollectionReference remoteCol = db.collection(FirestoreCollections.USERS)
                .document(userId)
                .collection(FirestoreCollections.PANTRY_ITEMS);

        try {
            // 1. Slanje lokalnih pending izmena ka Firestore-u
            List<PantryItemEntity> pending = dao.getPendingSyncItems(userId);
            for (PantryItemEntity item : pending) {
                if (PantryItemEntity.SYNC_PENDING_DELETE.equals(item.syncStatus)) {
                    Tasks.await(remoteCol.document(item.id).delete());
                    dao.hardDelete(item.id);
                } else {
                    Map<String, Object> doc = new HashMap<>();
                    doc.put("id", item.id);
                    doc.put("userId", item.userId);
                    doc.put("ingredientId", item.ingredientId);
                    doc.put("ingredientName", item.ingredientName);
                    doc.put("ingredientType", item.ingredientType);
                    doc.put("brand", item.brand);
                    doc.put("barcode", item.barcode);
                    doc.put("quantity", item.quantity);
                    doc.put("unit", item.unit);
                    doc.put("expiryDateMillis", item.expiryDateMillis);
                    doc.put("lastModifiedAt", item.lastModifiedAt);

                    Tasks.await(remoteCol.document(item.id).set(doc));
                    item.syncStatus = PantryItemEntity.SYNC_SYNCED;
                    dao.upsert(item);
                }
            }

            // 2. Povlačenje udaljenih stavki (Last-Write-Wins po lastModifiedAt)
            QuerySnapshot remoteSnap = Tasks.await(remoteCol.get());
            if (remoteSnap != null) {
                for (DocumentSnapshot doc : remoteSnap.getDocuments()) {
                    String id = doc.getId();
                    Long remoteMod = doc.getLong("lastModifiedAt");
                    long remoteTs = remoteMod != null ? remoteMod : 0L;

                    PantryItemEntity local = dao.findByIdSync(id);
                    if (local == null || (PantryItemEntity.SYNC_SYNCED.equals(local.syncStatus) && remoteTs > local.lastModifiedAt)) {
                        PantryItemEntity merged = new PantryItemEntity();
                        merged.id = id;
                        merged.userId = userId;
                        merged.ingredientId = doc.getString("ingredientId");
                        String name = doc.getString("ingredientName");
                        merged.ingredientName = name != null ? name : "";
                        String type = doc.getString("ingredientType");
                        merged.ingredientType = type != null ? type : "GENERIC";
                        merged.brand = doc.getString("brand");
                        merged.barcode = doc.getString("barcode");
                        merged.quantity = doc.getDouble("quantity");
                        merged.unit = doc.getString("unit");
                        merged.expiryDateMillis = doc.getLong("expiryDateMillis");
                        merged.lastModifiedAt = remoteTs;
                        merged.syncStatus = PantryItemEntity.SYNC_SYNCED;
                        dao.upsert(merged);
                    }
                }
            }

            return Result.success();
        } catch (Exception e) {
            return Result.retry();
        }
    }
}
