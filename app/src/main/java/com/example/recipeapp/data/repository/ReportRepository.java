package com.example.recipeapp.data.repository;

import android.content.Context;
import android.text.TextUtils;

import com.example.recipeapp.core.notification.NotificationHelper;
import com.example.recipeapp.core.util.FirebaseGuard;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.remote.firebase.FirestoreCollections;
import com.example.recipeapp.domain.model.ContentReport;
import com.example.recipeapp.domain.model.Recipe;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Prijavljivanje neprikladnog sadržaja (recept, komentar, fotografija) i
 * moderatorsko upravljanje prijavama (tačke 9 i 9.1).
 */
public class ReportRepository {

    public void submitReport(ContentReport report, ResultCallback<ContentReport> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije povezan.");
            return;
        }
        String id = UUID.randomUUID().toString();
        report.setId(id);
        report.setStatus(ContentReport.STATUS_NEW);
        report.setCreatedAt(System.currentTimeMillis());

        db.collection(FirestoreCollections.REPORTS)
                .document(id)
                .set(report)
                .addOnSuccessListener(unused -> callback.onSuccess(report))
                .addOnFailureListener(e -> callback.onError("Greška pri slanju prijave: " + e.getMessage()));
    }

    public void getReportsByUser(String userId, ResultCallback<List<ContentReport>> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null || TextUtils.isEmpty(userId)) {
            callback.onSuccess(new ArrayList<>());
            return;
        }
        db.collection(FirestoreCollections.REPORTS)
                .whereEqualTo("reporterId", userId)
                .get()
                .addOnSuccessListener(query -> {
                    List<ContentReport> list = new ArrayList<>();
                    if (query != null) {
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            ContentReport r = doc.toObject(ContentReport.class);
                            if (r != null) {
                                if (TextUtils.isEmpty(r.getId())) r.setId(doc.getId());
                                list.add(r);
                            }
                        }
                    }
                    list.sort((a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> callback.onError("Greška pri učitavanju prijava: " + e.getMessage()));
    }

    /**
     * Povlačenje sopstvene prijave — dozvoljeno isključivo dok je status "NEW".
     */
    public void withdrawReport(ContentReport report, ResultCallback<Void> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije povezan.");
            return;
        }
        if (!ContentReport.STATUS_NEW.equals(report.getStatus())) {
            callback.onError("Prijavu je moguće povući samo dok nije obrađena.");
            return;
        }
        db.collection(FirestoreCollections.REPORTS)
                .document(report.getId())
                .delete()
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError("Greška pri povlačenju prijave: " + e.getMessage()));
    }

    public void getAllReports(ResultCallback<List<ContentReport>> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onSuccess(new ArrayList<>());
            return;
        }
        db.collection(FirestoreCollections.REPORTS)
                .get()
                .addOnSuccessListener(query -> {
                    List<ContentReport> list = new ArrayList<>();
                    if (query != null) {
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            ContentReport r = doc.toObject(ContentReport.class);
                            if (r != null) {
                                if (TextUtils.isEmpty(r.getId())) r.setId(doc.getId());
                                list.add(r);
                            }
                        }
                    }
                    list.sort((a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> callback.onError("Greška pri učitavanju prijava: " + e.getMessage()));
    }

    /**
     * Admin prihvata prijavu, uklanja prijavljeni sadržaj (ako je označeno) i šalje notifikaciju korisniku.
     */
    public void acceptReport(Context context, ContentReport report, String adminUid,
                             boolean removeContent, ResultCallback<Void> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije povezan.");
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", ContentReport.STATUS_ACCEPTED);
        updates.put("resolvedAt", System.currentTimeMillis());
        updates.put("resolvedByAdminId", adminUid);

        db.collection(FirestoreCollections.REPORTS)
                .document(report.getId())
                .update(updates)
                .addOnSuccessListener(unused -> {
                    if (removeContent) {
                        removeReportedContent(db, report);
                    }
                    NotificationHelper.sendAndPersist(
                            context,
                            report.getReporterId(),
                            NotificationHelper.CHANNEL_MODERATION,
                            NotificationHelper.TYPE_REPORT_DECISION,
                            "Prijava je prihvaćena",
                            "Vaša prijava za " + targetLabel(report.getTargetType())
                                    + " je prihvaćena" + (removeContent ? " i sadržaj je uklonjen." : "."),
                            report.getId(),
                            false
                    );
                    callback.onSuccess(null);
                })
                .addOnFailureListener(e -> callback.onError("Greška pri obradi prijave: " + e.getMessage()));
    }

    /**
     * Admin odbija prijavu uz OBAVEZAN razlog odbijenice i šalje notifikaciju korisniku.
     */
    public void rejectReport(Context context, ContentReport report, String adminUid,
                             String rejectionReason, ResultCallback<Void> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije povezan.");
            return;
        }
        String reason = rejectionReason != null ? rejectionReason.trim() : "";
        if (TextUtils.isEmpty(reason)) {
            callback.onError("Morate navesti razlog odbijanja prijave.");
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", ContentReport.STATUS_REJECTED);
        updates.put("adminRejectionReason", reason);
        updates.put("resolvedAt", System.currentTimeMillis());
        updates.put("resolvedByAdminId", adminUid);

        db.collection(FirestoreCollections.REPORTS)
                .document(report.getId())
                .update(updates)
                .addOnSuccessListener(unused -> {
                    NotificationHelper.sendAndPersist(
                            context,
                            report.getReporterId(),
                            NotificationHelper.CHANNEL_MODERATION,
                            NotificationHelper.TYPE_REPORT_DECISION,
                            "Prijava je odbijena",
                            "Vaša prijava za " + targetLabel(report.getTargetType())
                                    + " je odbijena. Razlog: " + reason,
                            report.getId(),
                            false
                    );
                    callback.onSuccess(null);
                })
                .addOnFailureListener(e -> callback.onError("Greška pri odbijanju prijave: " + e.getMessage()));
    }

    private void removeReportedContent(FirebaseFirestore db, ContentReport report) {
        String type = report.getTargetType();
        if (ContentReport.TARGET_RECIPE.equals(type) && !TextUtils.isEmpty(report.getRecipeId())) {
            db.collection(FirestoreCollections.RECIPES)
                    .document(report.getRecipeId())
                    .update("deleted", true, "updatedAt", System.currentTimeMillis());
        } else if (ContentReport.TARGET_COMMENT.equals(type)
                && !TextUtils.isEmpty(report.getRecipeId())
                && !TextUtils.isEmpty(report.getTargetId())) {
            db.collection(FirestoreCollections.RECIPES)
                    .document(report.getRecipeId())
                    .collection(FirestoreCollections.COMMENTS)
                    .document(report.getTargetId())
                    .update("deleted", true, "updatedAt", System.currentTimeMillis());
        } else if (ContentReport.TARGET_PHOTO.equals(type) && !TextUtils.isEmpty(report.getRecipeId())) {
            String photoUrl = report.getTargetImageUrl();
            if (TextUtils.isEmpty(photoUrl)) return;
            // Ako je fotografija iz komentara, targetId je ID komentara (različit od recipeId)
            if (!TextUtils.isEmpty(report.getTargetId()) && !report.getTargetId().equals(report.getRecipeId())) {
                db.collection(FirestoreCollections.RECIPES)
                        .document(report.getRecipeId())
                        .collection(FirestoreCollections.COMMENTS)
                        .document(report.getTargetId())
                        .update("imageUrls", FieldValue.arrayRemove(photoUrl));
            } else {
                // Fotografija sa recepta (glavna ili dodatna)
                db.collection(FirestoreCollections.RECIPES)
                        .document(report.getRecipeId())
                        .get()
                        .addOnSuccessListener(doc -> {
                            Recipe r = doc != null ? doc.toObject(Recipe.class) : null;
                            if (r == null) return;
                            if (photoUrl.equals(r.getMainImageUrl())) {
                                db.collection(FirestoreCollections.RECIPES)
                                        .document(report.getRecipeId())
                                        .update("mainImageUrl", null);
                            } else {
                                db.collection(FirestoreCollections.RECIPES)
                                        .document(report.getRecipeId())
                                        .update("additionalImageUrls", FieldValue.arrayRemove(photoUrl));
                            }
                        });
            }
        }
    }

    public static String targetLabel(String targetType) {
        if (ContentReport.TARGET_RECIPE.equals(targetType)) return "recept";
        if (ContentReport.TARGET_COMMENT.equals(targetType)) return "komentar";
        if (ContentReport.TARGET_PHOTO.equals(targetType)) return "fotografiju";
        return "sadržaj";
    }

    public static String statusLabel(String status) {
        if (ContentReport.STATUS_NEW.equals(status)) return "Nova";
        if (ContentReport.STATUS_ACCEPTED.equals(status)) return "Prihvaćena";
        if (ContentReport.STATUS_REJECTED.equals(status)) return "Odbijena";
        return status;
    }
}
