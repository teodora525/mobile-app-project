package com.example.recipeapp.ui.shopping;

import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.example.recipeapp.R;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.local.AppDatabase;
import com.example.recipeapp.data.local.entity.PantryItemEntity;
import com.example.recipeapp.data.repository.ShoppingListRepository;
import com.example.recipeapp.domain.model.Recipe;
import com.example.recipeapp.domain.model.RecipeIngredient;
import com.example.recipeapp.domain.model.ShoppingList;
import com.example.recipeapp.domain.model.ShoppingListItem;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.domain.usecase.RecipeScalingCalculator;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Dijalog za dodavanje sastojaka iz recepta na listu za kupovinu (tačka 11.1):
 * - Poštuje skalirane količine (selectedServings)
 * - Podržava: sve sastojke / samo nedostajuće iz evidencije namirnica / ručni izbor
 * - Dodavanje na postojeću aktivnu listu ili kreiranje nove liste
 */
public final class AddFromRecipeDialogHelper {
    private AddFromRecipeDialogHelper() {
    }

    public static void show(Context context, @Nullable User currentUser, Recipe recipe, int scaledServings) {
        if (currentUser == null) {
            Toast.makeText(context, "Prijavite se da biste koristili liste za kupovinu.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (recipe.getIngredients().isEmpty()) {
            Toast.makeText(context, "Recept nema definisane sastojke.", Toast.LENGTH_SHORT).show();
            return;
        }

        ShoppingListRepository repo = new ShoppingListRepository();
        repo.getLists(currentUser.getUid(), false, new ResultCallback<List<ShoppingList>>() {
            @Override
            public void onSuccess(List<ShoppingList> activeLists) {
                AppDatabase.IO_EXECUTOR.execute(() -> {
                    List<PantryItemEntity> pantry = AppDatabase.getInstance(context)
                            .pantryDao().getActiveForUserSync(currentUser.getUid());
                    Set<String> ownedIds = new HashSet<>();
                    Set<String> ownedNames = new HashSet<>();
                    for (PantryItemEntity p : pantry) {
                        if (!TextUtils.isEmpty(p.ingredientId)) ownedIds.add(p.ingredientId);
                        if (!TextUtils.isEmpty(p.ingredientName)) ownedNames.add(p.ingredientName.trim().toLowerCase());
                    }
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(() ->
                            showDialogInternal(context, currentUser, recipe, scaledServings, activeLists, ownedIds, ownedNames));
                });
            }

            @Override
            public void onError(String message) {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private static void showDialogInternal(
            Context context,
            User currentUser,
            Recipe recipe,
            int scaledServings,
            List<ShoppingList> activeLists,
            Set<String> ownedIds,
            Set<String> ownedNames
    ) {
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_add_from_recipe, null);

        TextView tvScaled = view.findViewById(R.id.tvScaledNote);
        Button btnAll = view.findViewById(R.id.btnSelectAllIngs);
        Button btnMissing = view.findViewById(R.id.btnSelectMissingIngs);
        Button btnClear = view.findViewById(R.id.btnClearIngs);
        ListView lvIngs = view.findViewById(R.id.lvRecipeIngredientsToShop);
        RadioGroup rgTarget = view.findViewById(R.id.rgTargetListMode);
        RadioButton rbExisting = view.findViewById(R.id.rbExistingList);
        RadioButton rbNew = view.findViewById(R.id.rbNewList);
        TextInputLayout tilExisting = view.findViewById(R.id.tilExistingList);
        AutoCompleteTextView actvExisting = view.findViewById(R.id.actvExistingLists);
        TextInputLayout tilNew = view.findViewById(R.id.tilNewListName);
        TextInputEditText etNewName = view.findViewById(R.id.etNewListName);

        int baseServings = Math.max(1, recipe.getServings());
        tvScaled.setText("Preračunate količine za " + scaledServings + " osobe (original: " + baseServings + ")");

        List<RecipeIngredient> ingredients = recipe.getIngredients();
        boolean[] selected = new boolean[ingredients.size()];
        for (int i = 0; i < selected.length; i++) selected[i] = true;

        ArrayAdapter<RecipeIngredient> adapter = new ArrayAdapter<RecipeIngredient>(
                context, android.R.layout.simple_list_item_multiple_choice, ingredients) {
            @NonNull
            @Override
            public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                TextView tv = (TextView) super.getView(position, convertView, parent);
                RecipeIngredient ing = getItem(position);
                if (ing != null) {
                    boolean inPantry = isOwned(ing, ownedIds, ownedNames);
                    String line = RecipeScalingCalculator.formatIngredientDisplay(ing, baseServings, scaledServings)
                            + (inPantry ? " (već imate)" : "");
                    tv.setText(line);
                    if (ing.isBranded()) {
                        tv.setTextColor(ContextCompat.getColor(context, R.color.branded_ingredient_text));
                        tv.setTypeface(null, Typeface.BOLD);
                    } else {
                        tv.setTextColor(ContextCompat.getColor(context, R.color.md_theme_onSurface));
                        tv.setTypeface(null, Typeface.NORMAL);
                    }
                    lvIngs.setItemChecked(position, selected[position]);
                }
                return tv;
            }
        };
        lvIngs.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        lvIngs.setAdapter(adapter);
        for (int i = 0; i < selected.length; i++) lvIngs.setItemChecked(i, true);

        lvIngs.setOnItemClickListener((p, v, pos, id) -> selected[pos] = lvIngs.isItemChecked(pos));

        btnAll.setOnClickListener(v -> {
            for (int i = 0; i < selected.length; i++) {
                selected[i] = true;
                lvIngs.setItemChecked(i, true);
            }
        });
        btnMissing.setOnClickListener(v -> {
            int missingCount = 0;
            for (int i = 0; i < selected.length; i++) {
                boolean missing = !isOwned(ingredients.get(i), ownedIds, ownedNames);
                selected[i] = missing;
                lvIngs.setItemChecked(i, missing);
                if (missing) missingCount++;
            }
            Toast.makeText(context,
                    missingCount == 0
                            ? "Već imate sve namirnice u svojoj evidenciji!"
                            : "Izabrano nedostajućih namirnica: " + missingCount,
                    Toast.LENGTH_SHORT).show();
        });
        btnClear.setOnClickListener(v -> {
            for (int i = 0; i < selected.length; i++) {
                selected[i] = false;
                lvIngs.setItemChecked(i, false);
            }
        });

        final ShoppingList[] selectedExistingList = new ShoppingList[1];
        if (activeLists.isEmpty()) {
            rbExisting.setEnabled(false);
            rbNew.setChecked(true);
            tilExisting.setVisibility(View.GONE);
            tilNew.setVisibility(View.VISIBLE);
            etNewName.setText("Kupovina za: " + recipe.getTitle());
        } else {
            List<String> listNames = new ArrayList<>();
            for (ShoppingList sl : activeLists) listNames.add(sl.getName());
            actvExisting.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_dropdown_item_1line, listNames));
            selectedExistingList[0] = activeLists.get(0);
            actvExisting.setText(listNames.get(0), false);
            actvExisting.setOnItemClickListener((p, v, pos, id) -> selectedExistingList[0] = activeLists.get(pos));
            etNewName.setText("Kupovina za: " + recipe.getTitle());
        }

        rgTarget.setOnCheckedChangeListener((g, checkedId) -> {
            boolean useExisting = (checkedId == R.id.rbExistingList);
            tilExisting.setVisibility(useExisting ? View.VISIBLE : View.GONE);
            tilNew.setVisibility(useExisting ? View.GONE : View.VISIBLE);
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle("Dodaj na listu za kupovinu")
                .setView(view)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Dodaj", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            ok.setOnClickListener(v -> {
                List<ShoppingListItem> toAdd = new ArrayList<>();
                for (int i = 0; i < ingredients.size(); i++) {
                    if (!selected[i]) continue;
                    RecipeIngredient ri = ingredients.get(i);
                    ShoppingListItem item = new ShoppingListItem();
                    item.setItemId(UUID.randomUUID().toString());
                    item.setIngredientId(ri.getIngredientId());
                    item.setIngredientName(ri.getName());
                    item.setIngredientType(ri.getType());
                    item.setBrand(ri.getBrand());
                    item.setQuantity(RecipeScalingCalculator.scaleQuantity(ri.getQuantity(), baseServings, scaledServings));
                    item.setUnit(ri.getUnit());
                    item.setPurchased(false);
                    toAdd.add(item);
                }

                if (toAdd.isEmpty()) {
                    Toast.makeText(context, "Izaberite bar jednu namirnicu.", Toast.LENGTH_SHORT).show();
                    return;
                }

                ShoppingList target;
                if (rbExisting.isChecked() && selectedExistingList[0] != null) {
                    target = selectedExistingList[0];
                } else {
                    String newName = etNewName.getText() != null ? etNewName.getText().toString().trim() : "";
                    if (TextUtils.isEmpty(newName)) {
                        Toast.makeText(context, "Unesite naziv nove liste.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    target = new ShoppingList();
                    target.setUserId(currentUser.getUid());
                    target.setName(newName);
                    target.setArchived(false);
                    target.setPermanent(false);
                }

                ShoppingListRepository.mergeItemsIntoList(target, toAdd);
                new ShoppingListRepository().saveList(context, target,
                        new ResultCallback<ShoppingListRepository.SaveResult>() {
                            @Override
                            public void onSuccess(ShoppingListRepository.SaveResult data) {
                                dialog.dismiss();
                                Toast.makeText(context,
                                        "Dodato " + toAdd.size() + " namirnica na listu \"" + target.getName() + "\"!",
                                        Toast.LENGTH_LONG).show();
                            }

                            @Override
                            public void onError(String message) {
                                Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
                            }
                        });
            });
        });

        dialog.show();
    }

    private static boolean isOwned(RecipeIngredient ri, Set<String> ownedIds, Set<String> ownedNames) {
        if (!TextUtils.isEmpty(ri.getIngredientId()) && ownedIds.contains(ri.getIngredientId())) {
            return true;
        }
        return !TextUtils.isEmpty(ri.getName()) && ownedNames.contains(ri.getName().trim().toLowerCase());
    }
}
