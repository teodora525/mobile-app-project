package com.example.recipeapp.data.repository;

import android.text.TextUtils;

import androidx.annotation.Nullable;

import com.example.recipeapp.core.util.FirebaseGuard;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.core.util.ValidationUtils;
import com.example.recipeapp.data.remote.firebase.FirestoreCollections;
import com.example.recipeapp.data.remote.firebase.SeedDataManager;
import com.example.recipeapp.domain.model.User;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.HashMap;
import java.util.Map;

public class AuthRepository {

    public boolean isLoggedIn() {
        FirebaseAuth auth = FirebaseGuard.getAuth();
        if (auth == null) return false;
        FirebaseUser user = auth.getCurrentUser();
        return user != null && user.isEmailVerified();
    }

    @Nullable
    public String getCurrentUserId() {
        FirebaseAuth auth = FirebaseGuard.getAuth();
        if (auth == null || auth.getCurrentUser() == null) return null;
        return auth.getCurrentUser().getUid();
    }

    @Nullable
    public FirebaseUser getFirebaseUser() {
        FirebaseAuth auth = FirebaseGuard.getAuth();
        return auth != null ? auth.getCurrentUser() : null;
    }

    public void register(String usernameRaw, String emailRaw, String password, ResultCallback<String> callback) {
        FirebaseAuth auth = FirebaseGuard.getAuth();
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (auth == null || db == null) {
            callback.onError("Firebase nije povezan. Dodaj app/google-services.json.");
            return;
        }

        String username = usernameRaw != null ? usernameRaw.trim() : "";
        String email = emailRaw != null ? emailRaw.trim().toLowerCase() : "";

        if (!ValidationUtils.isValidUsername(username)) {
            callback.onError("Korisničko ime mora imati 3-24 znaka (slova, brojevi, tačka ili donja crta).");
            return;
        }
        if (!ValidationUtils.isValidEmail(email)) {
            callback.onError("Unesite ispravnu email adresu.");
            return;
        }
        String passError = ValidationUtils.validatePassword(password);
        if (passError != null) {
            callback.onError(passError);
            return;
        }

        String usernameLower = username.toLowerCase();

        // 1. Provera jedinstvenosti korisničkog imena
        db.collection(FirestoreCollections.USERNAMES)
                .document(usernameLower)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc != null && doc.exists()) {
                        callback.onError("Korisničko ime \"" + username + "\" je već zauzeto.");
                        return;
                    }
                    // 2. Kreiranje naloga u Firebase Auth (proverava i jedinstvenost email-a)
                    auth.createUserWithEmailAndPassword(email, password)
                            .addOnSuccessListener(result -> {
                                FirebaseUser firebaseUser = result.getUser();
                                if (firebaseUser == null) {
                                    callback.onError("Greška pri kreiranju korisnika.");
                                    return;
                                }
                                String uid = firebaseUser.getUid();
                                String role = SeedDataManager.DEFAULT_ADMIN_EMAIL.equalsIgnoreCase(email)
                                        ? User.ROLE_ADMIN : User.ROLE_USER;

                                User userModel = new User(uid, username, email, role);
                                Map<String, Object> usernameIndex = new HashMap<>();
                                usernameIndex.put("uid", uid);
                                usernameIndex.put("email", email);
                                usernameIndex.put("username", username);

                                WriteBatch batch = db.batch();
                                batch.set(db.collection(FirestoreCollections.USERS).document(uid), userModel);
                                batch.set(db.collection(FirestoreCollections.USERNAMES).document(usernameLower), usernameIndex);

                                batch.commit()
                                        .addOnSuccessListener(unused -> firebaseUser.sendEmailVerification()
                                                .addOnCompleteListener(verifyTask -> {
                                                    auth.signOut();
                                                    if (verifyTask.isSuccessful()) {
                                                        callback.onSuccess("Registracija uspešna! Aktivacioni mejl je poslat na "
                                                                + email + ". Potvrdite mejl pre prijave.");
                                                    } else {
                                                        callback.onSuccess("Nalog je kreiran, ali slanje aktivacionog mejla nije uspelo. Pokušajte ponovo sa ekrana prijave.");
                                                    }
                                                }))
                                        .addOnFailureListener(e -> callback.onError("Greška pri čuvanju profila: " + e.getMessage()));
                            })
                            .addOnFailureListener(e -> {
                                if (e instanceof FirebaseAuthUserCollisionException) {
                                    callback.onError("Nalog sa ovom email adresom već postoji.");
                                } else {
                                    callback.onError("Greška pri registraciji: " + e.getMessage());
                                }
                            });
                })
                .addOnFailureListener(e -> callback.onError("Greška pri proveri korisničkog imena: " + e.getMessage()));
    }

    public void login(String identifierRaw, String password, ResultCallback<User> callback) {
        FirebaseAuth auth = FirebaseGuard.getAuth();
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (auth == null || db == null) {
            callback.onError("Firebase nije povezan. Dodaj app/google-services.json.");
            return;
        }

        String identifier = identifierRaw != null ? identifierRaw.trim() : "";
        if (TextUtils.isEmpty(identifier) || TextUtils.isEmpty(password)) {
            callback.onError("Unesite korisničko ime ili email i lozinku.");
            return;
        }

        if (identifier.contains("@")) {
            signInWithEmail(auth, db, identifier.toLowerCase(), password, callback);
        } else {
            // Prijava putem korisničkog imena -> pronalazimo email u kolekciji usernames
            db.collection(FirestoreCollections.USERNAMES)
                    .document(identifier.toLowerCase())
                    .get()
                    .addOnSuccessListener(doc -> {
                        if (doc == null || !doc.exists()) {
                            callback.onError("Neispravno korisničko ime ili lozinka.");
                            return;
                        }
                        String resolvedEmail = doc.getString("email");
                        if (TextUtils.isEmpty(resolvedEmail)) {
                            callback.onError("Nalog nije ispravno konfigurisan.");
                            return;
                        }
                        signInWithEmail(auth, db, resolvedEmail, password, callback);
                    })
                    .addOnFailureListener(e -> callback.onError("Greška pri prijavi: " + e.getMessage()));
        }
    }

    private void signInWithEmail(FirebaseAuth auth, FirebaseFirestore db, String email,
                                 String password, ResultCallback<User> callback) {
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser fUser = authResult.getUser();
                    if (fUser == null) {
                        callback.onError("Prijava nije uspela.");
                        return;
                    }
                    fUser.reload().addOnCompleteListener(reloadTask -> {
                        if (!fUser.isEmailVerified()) {
                            callback.onError("EMAIL_NOT_VERIFIED");
                            return;
                        }
                        db.collection(FirestoreCollections.USERS)
                                .document(fUser.getUid())
                                .get()
                                .addOnSuccessListener(snapshot -> {
                                    User user = snapshot != null ? snapshot.toObject(User.class) : null;
                                    if (user == null) {
                                        // Fallback ako je nalog kreiran ručno u Firebase Console (npr. admin)
                                        String fallbackRole = SeedDataManager.DEFAULT_ADMIN_EMAIL.equalsIgnoreCase(email)
                                                ? User.ROLE_ADMIN : User.ROLE_USER;
                                        String fallbackUsername = email.split("@")[0];
                                        user = new User(fUser.getUid(), fallbackUsername, email, fallbackRole);
                                        db.collection(FirestoreCollections.USERS).document(fUser.getUid()).set(user);
                                    }
                                    callback.onSuccess(user);
                                })
                                .addOnFailureListener(e -> callback.onError("Greška pri učitavanju profila: " + e.getMessage()));
                    });
                })
                .addOnFailureListener(e -> callback.onError("Neispravni kredencijali ili nalog ne postoji."));
    }

    public void resendVerificationEmail(ResultCallback<String> callback) {
        FirebaseAuth auth = FirebaseGuard.getAuth();
        if (auth == null || auth.getCurrentUser() == null) {
            callback.onError("Prvo pokušajte prijavu da bismo znali kome da pošaljemo mejl.");
            return;
        }
        auth.getCurrentUser().sendEmailVerification()
                .addOnSuccessListener(unused -> {
                    auth.signOut();
                    callback.onSuccess("Aktivacioni mejl je ponovo poslat. Proverite inbox i spam folder.");
                })
                .addOnFailureListener(e -> callback.onError("Slanje mejla nije uspelo: " + e.getMessage()));
    }

    public void sendPasswordReset(String identifierRaw, ResultCallback<String> callback) {
        FirebaseAuth auth = FirebaseGuard.getAuth();
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (auth == null || db == null) {
            callback.onError("Firebase nije povezan. Dodaj app/google-services.json.");
            return;
        }

        String identifier = identifierRaw != null ? identifierRaw.trim() : "";
        if (TextUtils.isEmpty(identifier)) {
            callback.onError("Unesite email adresu ili korisničko ime.");
            return;
        }

        if (identifier.contains("@")) {
            auth.sendPasswordResetEmail(identifier.toLowerCase())
                    .addOnSuccessListener(unused -> callback.onSuccess("Link za resetovanje lozinke je poslat na " + identifier))
                    .addOnFailureListener(e -> callback.onError("Greška: " + e.getMessage()));
        } else {
            db.collection(FirestoreCollections.USERNAMES)
                    .document(identifier.toLowerCase())
                    .get()
                    .addOnSuccessListener(doc -> {
                        if (doc == null || !doc.exists() || TextUtils.isEmpty(doc.getString("email"))) {
                            callback.onError("Korisnik nije pronađen.");
                            return;
                        }
                        String email = doc.getString("email");
                        auth.sendPasswordResetEmail(email)
                                .addOnSuccessListener(unused -> callback.onSuccess("Link za resetovanje lozinke je poslat na povezanu email adresu."))
                                .addOnFailureListener(e -> callback.onError("Greška: " + e.getMessage()));
                    })
                    .addOnFailureListener(e -> callback.onError("Greška: " + e.getMessage()));
        }
    }

    public void changePassword(String currentPassword, String newPassword, ResultCallback<String> callback) {
        FirebaseAuth auth = FirebaseGuard.getAuth();
        if (auth == null || auth.getCurrentUser() == null || auth.getCurrentUser().getEmail() == null) {
            callback.onError("Morate biti prijavljeni da biste promenili lozinku.");
            return;
        }
        String passErr = ValidationUtils.validatePassword(newPassword);
        if (passErr != null) {
            callback.onError(passErr);
            return;
        }

        FirebaseUser user = auth.getCurrentUser();
        AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), currentPassword);
        user.reauthenticate(credential)
                .addOnSuccessListener(unused -> user.updatePassword(newPassword)
                        .addOnSuccessListener(u -> callback.onSuccess("Lozinka je uspešno promenjena."))
                        .addOnFailureListener(e -> callback.onError("Greška pri promeni lozinke: " + e.getMessage())))
                .addOnFailureListener(e -> callback.onError("Trenutna lozinka nije tačna."));
    }

    public void logout() {
        FirebaseAuth auth = FirebaseGuard.getAuth();
        if (auth != null) {
            auth.signOut();
        }
    }
}
