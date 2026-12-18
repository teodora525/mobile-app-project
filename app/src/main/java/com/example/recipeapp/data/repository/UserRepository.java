package com.example.recipeapp.data.repository;

import androidx.annotation.Nullable;

import com.example.recipeapp.core.util.FirebaseGuard;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.remote.firebase.FirestoreCollections;
import com.example.recipeapp.domain.model.Recipe;
import com.example.recipeapp.domain.model.User;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class UserRepository {

    public void getUserById(String uid, ResultCallback<User> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije konfigurisan.");
            return;
        }
        db.collection(FirestoreCollections.USERS)
                .document(uid)
                .get()
                .addOnSuccessListener(doc -> {
                    User user = doc != null ? doc.toObject(User.class) : null;
                    if (user == null) {
                        callback.onError("Korisnički profil nije pronađen.");
                    } else {
                        callback.onSuccess(user);
                    }
                })
                .addOnFailureListener(e -> callback.onError("Greška: " + e.getMessage()));
    }

    /**
     * Izmena profilne slike, biografije i regiona.
     * Korisničko ime se ne menja, a izmena regiona NE menja već objavljene recepte (specifikacija 2).
     */
    public void updateProfile(String uid, @Nullable String profileImageUrl, String region, String bio,
                              ResultCallback<Void> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije konfigurisan.");
            return;
        }
        Map<String, Object> updates = new HashMap<>();
        updates.put("region", region != null ? region.trim() : "");
        updates.put("bio", bio != null ? bio.trim() : "");
        if (profileImageUrl != null) {
            updates.put("profileImageUrl", profileImageUrl);
        }

        db.collection(FirestoreCollections.USERS)
                .document(uid)
                .update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError("Greška pri čuvanju profila: " + e.getMessage()));
    }

    public void setFavoriteRecipe(String uid, String recipeId, boolean favorite, ResultCallback<Void> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije konfigurisan.");
            return;
        }
        FieldValue op = favorite ? FieldValue.arrayUnion(recipeId) : FieldValue.arrayRemove(recipeId);
        db.collection(FirestoreCollections.USERS)
                .document(uid)
                .update("favoriteRecipeIds", op)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError("Greška pri ažuriranju omiljenih: " + e.getMessage()));
    }

    public void getRecipesByAuthor(String authorId, ResultCallback<List<Recipe>> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onSuccess(Collections.emptyList());
            return;
        }
        db.collection(FirestoreCollections.RECIPES)
                .whereEqualTo("authorId", authorId)
                .get()
                .addOnSuccessListener(query -> {
                    List<Recipe> list = new ArrayList<>();
                    if (query != null) {
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            Recipe r = doc.toObject(Recipe.class);
                            if (r != null && !r.isDeleted()) {
                                if (r.getId() == null) r.setId(doc.getId());
                                list.add(r);
                            }
                        }
                    }
                    list.sort((a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> callback.onError("Greška pri učitavanju recepata: " + e.getMessage()));
    }

    public void getFavoriteRecipes(List<String> favoriteIds, ResultCallback<List<Recipe>> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null || favoriteIds == null || favoriteIds.isEmpty()) {
            callback.onSuccess(Collections.emptyList());
            return;
        }
        // Učitavamo sve ne-obrisane recepte i filtriramo po favoriteIds (izbegava Firestore limit od 10 u whereIn)
        db.collection(FirestoreCollections.RECIPES)
                .get()
                .addOnSuccessListener(query -> {
                    List<Recipe> result = new ArrayList<>();
                    if (query != null) {
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            Recipe r = doc.toObject(Recipe.class);
                            if (r != null && !r.isDeleted()) {
                                if (r.getId() == null) r.setId(doc.getId());
                                if (favoriteIds.contains(r.getId())) {
                                    result.add(r);
                                }
                            }
                        }
                    }
                    result.sort((a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
                    callback.onSuccess(result);
                })
                .addOnFailureListener(e -> callback.onError("Greška pri učitavanju omiljenih recepata: " + e.getMessage()));
    }

    public void getAllUsers(ResultCallback<List<User>> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onSuccess(Collections.emptyList());
            return;
        }
        db.collection(FirestoreCollections.USERS)
                .get()
                .addOnSuccessListener(query -> {
                    List<User> list = new ArrayList<>();
                    if (query != null) {
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            User u = doc.toObject(User.class);
                            if (u != null) list.add(u);
                        }
                    }
                    list.sort((a, b) -> {
                        String ua = a.getUsername() != null ? a.getUsername() : "";
                        String ub = b.getUsername() != null ? b.getUsername() : "";
                        return ua.compareToIgnoreCase(ub);
                    });
                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> callback.onError("Greška pri učitavanju korisnika: " + e.getMessage()));
    }

    public void setUserRole(String targetUid, String newRole, ResultCallback<Void> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije konfigurisan.");
            return;
        }
        db.collection(FirestoreCollections.USERS)
                .document(targetUid)
                .update("role", newRole)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError("Greška pri promeni uloge: " + e.getMessage()));
    }
}
