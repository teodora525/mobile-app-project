package com.example.recipeapp.data.repository;

import android.content.Context;
import android.text.TextUtils;

import com.example.recipeapp.core.config.DemoConfig;
import com.example.recipeapp.core.notification.NotificationHelper;
import com.example.recipeapp.core.notification.ReminderWorker;
import com.example.recipeapp.core.util.FirebaseGuard;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.remote.firebase.FirestoreCollections;
import com.example.recipeapp.domain.model.ShoppingList;
import com.example.recipeapp.domain.model.ShoppingListItem;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Upravljanje aktivnim listama za kupovinu, dodavanjem iz recepta,
 * podsetnicima za planiranu kupovinu i arhivom kupovine (tačke 11, 11.1, 11.2).
 */
public class ShoppingListRepository {

    public static class SaveResult {
        public final ShoppingList list;
        public final boolean autoArchived;

        public SaveResult(ShoppingList list, boolean autoArchived) {
            this.list = list;
            this.autoArchived = autoArchived;
        }
    }

    public void getLists(String userId, boolean archived, ResultCallback<List<ShoppingList>> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null || TextUtils.isEmpty(userId)) {
            callback.onSuccess(new ArrayList<>());
            return;
        }
        db.collection(FirestoreCollections.USERS)
                .document(userId)
                .collection(FirestoreCollections.SHOPPING_LISTS)
                .whereEqualTo("archived", archived)
                .get()
                .addOnSuccessListener(query -> {
                    List<ShoppingList> lists = new ArrayList<>();
                    if (query != null) {
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            ShoppingList sl = doc.toObject(ShoppingList.class);
                            if (sl != null) {
                                if (TextUtils.isEmpty(sl.getId())) sl.setId(doc.getId());
                                lists.add(sl);
                            }
                        }
                    }
                    lists.sort((a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
                    callback.onSuccess(lists);
                })
                .addOnFailureListener(e -> callback.onError("Greška pri učitavanju lista za kupovinu: " + e.getMessage()));
    }

    public void getListById(String userId, String listId, ResultCallback<ShoppingList> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null || TextUtils.isEmpty(userId) || TextUtils.isEmpty(listId)) {
            callback.onError("Lista za kupovinu nije pronađena.");
            return;
        }
        db.collection(FirestoreCollections.USERS)
                .document(userId)
                .collection(FirestoreCollections.SHOPPING_LISTS)
                .document(listId)
                .get()
                .addOnSuccessListener(doc -> {
                    ShoppingList sl = doc != null ? doc.toObject(ShoppingList.class) : null;
                    if (sl == null) {
                        callback.onError("Lista za kupovinu nije pronađena.");
                    } else {
                        if (TextUtils.isEmpty(sl.getId())) sl.setId(doc.getId());
                        callback.onSuccess(sl);
                    }
                })
                .addOnFailureListener(e -> callback.onError("Greška: " + e.getMessage()));
    }

    public void saveList(Context context, ShoppingList list, ResultCallback<SaveResult> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null || TextUtils.isEmpty(list.getUserId())) {
            callback.onError("Morate biti prijavljeni da biste čuvali liste za kupovinu.");
            return;
        }
        if (TextUtils.isEmpty(list.getId())) {
            list.setId(UUID.randomUUID().toString());
        }
        if (list.getCreatedAt() <= 0L) {
            list.setCreatedAt(System.currentTimeMillis());
        }

        // Automatsko arhiviranje kada su sve namirnice kupljene (ukoliko lista nije trajno aktivna)
        boolean autoArchived = false;
        if (!list.isArchived() && !list.isPermanent() && !list.getItems().isEmpty()) {
            boolean allPurchased = true;
            for (ShoppingListItem item : list.getItems()) {
                if (!item.isPurchased()) {
                    allPurchased = false;
                    break;
                }
            }
            if (allPurchased) {
                list.setArchived(true);
                autoArchived = true;
            }
        }

        final boolean finalAutoArchived = autoArchived;
        db.collection(FirestoreCollections.USERS)
                .document(list.getUserId())
                .collection(FirestoreCollections.SHOPPING_LISTS)
                .document(list.getId())
                .set(list)
                .addOnSuccessListener(unused -> {
                    schedulePlannedReminderIfNeeded(context, list);
                    callback.onSuccess(new SaveResult(list, finalAutoArchived));
                })
                .addOnFailureListener(e -> callback.onError("Greška pri čuvanju liste: " + e.getMessage()));
    }

    public void deleteList(String userId, String listId, ResultCallback<Void> callback) {
        FirebaseFirestore db = FirebaseGuard.getFirestore();
        if (db == null) {
            callback.onError("Firebase nije povezan.");
            return;
        }
        db.collection(FirestoreCollections.USERS)
                .document(userId)
                .collection(FirestoreCollections.SHOPPING_LISTS)
                .document(listId)
                .delete()
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError("Greška pri brisanju liste: " + e.getMessage()));
    }

    /**
     * Kloniranje arhivirane liste u novu aktivnu listu (tačka 11.2).
     */
    public void cloneFromArchived(Context context, ShoppingList archived, String newName,
                                  ResultCallback<SaveResult> callback) {
        ShoppingList copy = new ShoppingList();
        copy.setId(UUID.randomUUID().toString());
        copy.setUserId(archived.getUserId());
        copy.setName(!TextUtils.isEmpty(newName) ? newName.trim() : (archived.getName() + " (nova)"));
        copy.setCreatedAt(System.currentTimeMillis());
        copy.setPlannedDateTimeMillis(null);
        copy.setPermanent(archived.isPermanent());
        copy.setArchived(false);

        List<ShoppingListItem> clonedItems = new ArrayList<>();
        for (ShoppingListItem orig : archived.getItems()) {
            ShoppingListItem item = new ShoppingListItem();
            item.setItemId(UUID.randomUUID().toString());
            item.setIngredientId(orig.getIngredientId());
            item.setIngredientName(orig.getIngredientName());
            item.setIngredientType(orig.getIngredientType());
            item.setBrand(orig.getBrand());
            item.setBarcode(orig.getBarcode());
            item.setQuantity(orig.getQuantity());
            item.setUnit(orig.getUnit());
            item.setPurchased(false);
            clonedItems.add(item);
        }
        copy.setItems(clonedItems);
        saveList(context, copy, callback);
    }

    /**
     * Ponovno aktiviranje arhivirane liste (tačka 11.2).
     */
    public void reactivateList(Context context, ShoppingList archived, ResultCallback<SaveResult> callback) {
        archived.setArchived(false);
        // Ako su sve stavke bile kupljene i lista nije trajna, poništavamo status kupljenog da ostane aktivna
        if (!archived.isPermanent()) {
            boolean allBought = !archived.getItems().isEmpty();
            for (ShoppingListItem item : archived.getItems()) {
                if (!item.isPurchased()) {
                    allBought = false;
                    break;
                }
            }
            if (allBought) {
                for (ShoppingListItem item : archived.getItems()) {
                    item.setPurchased(false);
                }
            }
        }
        saveList(context, archived, callback);
    }

    /**
     * Dodaje ili spaja stavke na listu za kupovinu (koristi se za dodavanje iz recepta i bar-kod skenera).
     */
    public static void mergeItemsIntoList(ShoppingList target, List<ShoppingListItem> incoming) {
        List<ShoppingListItem> current = target.getItems();
        for (ShoppingListItem add : incoming) {
            ShoppingListItem match = null;
            for (ShoppingListItem existing : current) {
                boolean sameBarcode = !TextUtils.isEmpty(add.getBarcode())
                        && add.getBarcode().equals(existing.getBarcode());
                boolean sameIng = !TextUtils.isEmpty(add.getIngredientId())
                        && add.getIngredientId().equals(existing.getIngredientId())
                        && safeEq(add.getUnit(), existing.getUnit());
                if (sameBarcode || sameIng) {
                    match = existing;
                    break;
                }
            }
            if (match != null) {
                double q1 = match.getQuantity() != null ? match.getQuantity() : 0.0;
                double q2 = add.getQuantity() != null ? add.getQuantity() : 1.0;
                match.setQuantity(q1 + q2);
                match.setPurchased(false);
            } else {
                if (TextUtils.isEmpty(add.getItemId())) {
                    add.setItemId(UUID.randomUUID().toString());
                }
                current.add(add);
            }
        }
        target.setItems(current);
    }

    private void schedulePlannedReminderIfNeeded(Context context, ShoppingList list) {
        if (list.isArchived() || list.getPlannedDateTimeMillis() == null) return;
        long now = System.currentTimeMillis();
        long delay = DemoConfig.isFastTimeEnabled(context)
                ? 10_000L
                : Math.max(list.getPlannedDateTimeMillis() - now, 5_000L);

        SimpleDateFormat df = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());
        String when = df.format(new Date(list.getPlannedDateTimeMillis()));

        ReminderWorker.schedule(
                context,
                "shopping_reminder_" + list.getId(),
                delay,
                list.getUserId(),
                NotificationHelper.TYPE_SHOPPING_REMINDER,
                "Podsetnik za kupovinu",
                "Planirana kupovina \"" + list.getName() + "\" (" + when + ") — stavki: " + list.getItems().size(),
                list.getId()
        );
    }

    private static boolean safeEq(String a, String b) {
        String sa = a != null ? a.trim().toLowerCase() : "";
        String sb = b != null ? b.trim().toLowerCase() : "";
        return sa.equals(sb);
    }
}
