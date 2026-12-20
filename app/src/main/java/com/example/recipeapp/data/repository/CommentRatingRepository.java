package com.example.recipeapp.data.repository;

import android.text.TextUtils;

import com.example.recipeapp.core.util.FirebaseGuard;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.remote.firebase.FirestoreCollections;
import com.example.recipeapp.domain.model.Comment;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Upravljanje ocenama (1-5 zvezdica, 1 po korisniku, izmenjiva) i diskusijom
 * (komentari, fotografije, izmena/brisanje, komentari na komentare) — tačka 8.
 */
public class CommentRatingRepository {

    public static class RatingSummary {
        public final double averageRating;
        public final int ratingCount;

        public RatingSummary(double averageRating, int ratingCount) {
            this.averageRating = averageRating;
            this.ratingCount = ratingCount;
        }
    }

    public void getUserRating(String recipeId, String userId, ResultCallback<Integer> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null || TextUtils.isEmpty(recipeId) || TextUtils.isEmpty(userId)) {
            callback.onSuccess(null);
            return;
        }
        db.collection(FirestoreCollections.RECIPES)
                .document(recipeId)
                .collection(FirestoreCollections.RATINGS)
                .document(userId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc != null && doc.exists() && doc.getLong("stars") != null) {
                        callback.onSuccess(doc.getLong("stars").intValue());
                    } else {
                        callback.onSuccess(null);
                    }
                })
                .addOnFailureListener(e -> callback.onSuccess(null));
    }

    public void submitRating(String recipeId, String userId, int stars, ResultCallback<RatingSummary> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije povezan.");
            return;
        }
        if (stars < 1 || stars > 5) {
            callback.onError("Ocena mora biti između 1 i 5 zvezdica.");
            return;
        }

        Map<String, Object> ratingDoc = new HashMap<>();
        ratingDoc.put("userId", userId);
        ratingDoc.put("stars", stars);
        ratingDoc.put("updatedAt", System.currentTimeMillis());

        db.collection(FirestoreCollections.RECIPES)
                .document(recipeId)
                .collection(FirestoreCollections.RATINGS)
                .document(userId)
                .set(ratingDoc)
                .addOnSuccessListener(unused -> recomputeRecipeRating(db, recipeId, callback))
                .addOnFailureListener(e -> callback.onError("Greška pri čuvanju ocene: " + e.getMessage()));
    }

    private void recomputeRecipeRating(FirebaseFirestore db, String recipeId, ResultCallback<RatingSummary> callback) {
        db.collection(FirestoreCollections.RECIPES)
                .document(recipeId)
                .collection(FirestoreCollections.RATINGS)
                .get()
                .addOnSuccessListener(query -> {
                    int count = 0;
                    double sum = 0;
                    if (query != null) {
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            Long val = doc.getLong("stars");
                            if (val != null && val >= 1 && val <= 5) {
                                sum += val;
                                count++;
                            }
                        }
                    }
                    double avg = count > 0 ? Math.round((sum / count) * 10.0) / 10.0 : 0.0;
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("averageRating", avg);
                    updates.put("ratingCount", count);

                    final int finalCount = count;
                    final double finalAvg = avg;
                    db.collection(FirestoreCollections.RECIPES)
                            .document(recipeId)
                            .update(updates)
                            .addOnSuccessListener(u -> callback.onSuccess(new RatingSummary(finalAvg, finalCount)))
                            .addOnFailureListener(e -> callback.onSuccess(new RatingSummary(finalAvg, finalCount)));
                })
                .addOnFailureListener(e -> callback.onError("Greška pri računanju prosečne ocene: " + e.getMessage()));
    }

    public void getComments(String recipeId, ResultCallback<List<Comment>> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null || TextUtils.isEmpty(recipeId)) {
            callback.onSuccess(new ArrayList<>());
            return;
        }
        db.collection(FirestoreCollections.RECIPES)
                .document(recipeId)
                .collection(FirestoreCollections.COMMENTS)
                .get()
                .addOnSuccessListener(query -> {
                    List<Comment> list = new ArrayList<>();
                    if (query != null) {
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            Comment c = doc.toObject(Comment.class);
                            if (c != null && !c.isDeleted()) {
                                if (TextUtils.isEmpty(c.getId())) c.setId(doc.getId());
                                list.add(c);
                            }
                        }
                    }
                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> callback.onError("Greška pri učitavanju komentara: " + e.getMessage()));
    }

    public void addComment(Comment comment, ResultCallback<Comment> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije povezan.");
            return;
        }
        String id = TextUtils.isEmpty(comment.getId()) ? UUID.randomUUID().toString() : comment.getId();
        comment.setId(id);
        long now = System.currentTimeMillis();
        comment.setCreatedAt(now);
        comment.setUpdatedAt(now);
        comment.setDeleted(false);

        db.collection(FirestoreCollections.RECIPES)
                .document(comment.getRecipeId())
                .collection(FirestoreCollections.COMMENTS)
                .document(id)
                .set(comment)
                .addOnSuccessListener(unused -> callback.onSuccess(comment))
                .addOnFailureListener(e -> callback.onError("Greška pri dodavanju komentara: " + e.getMessage()));
    }

    public void updateComment(String recipeId, String commentId, String newText,
                              List<String> newImages, ResultCallback<Void> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije povezan.");
            return;
        }
        Map<String, Object> updates = new HashMap<>();
        updates.put("text", newText);
        updates.put("imageUrls", newImages != null ? newImages : new ArrayList<>());
        updates.put("updatedAt", System.currentTimeMillis());

        db.collection(FirestoreCollections.RECIPES)
                .document(recipeId)
                .collection(FirestoreCollections.COMMENTS)
                .document(commentId)
                .update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError("Greška pri izmeni komentara: " + e.getMessage()));
    }

    public void deleteComment(String recipeId, String commentId, ResultCallback<Void> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije povezan.");
            return;
        }
        db.collection(FirestoreCollections.RECIPES)
                .document(recipeId)
                .collection(FirestoreCollections.COMMENTS)
                .document(commentId)
                .update("deleted", true, "updatedAt", System.currentTimeMillis())
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError("Greška pri brisanju komentara: " + e.getMessage()));
    }
}
