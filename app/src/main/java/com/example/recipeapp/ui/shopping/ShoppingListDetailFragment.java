package com.example.recipeapp.ui.shopping;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.recipeapp.R;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.repository.CatalogRepository;
import com.example.recipeapp.data.repository.ShoppingListRepository;
import com.example.recipeapp.databinding.FragmentShoppingListDetailBinding;
import com.example.recipeapp.databinding.ItemShoppingItemBinding;
import com.example.recipeapp.domain.model.Ingredient;
import com.example.recipeapp.domain.model.ShoppingList;
import com.example.recipeapp.domain.model.ShoppingListItem;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.domain.usecase.RecipeScalingCalculator;
import com.example.recipeapp.ui.auth.SessionViewModel;
import com.example.recipeapp.ui.pantry.BarcodeScannerFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Detalji jedne liste za kupovinu (aktivne ili arhivirane) — tačke 11, 11.1 i 11.2.
 */
public class ShoppingListDetailFragment extends Fragment {
    private FragmentShoppingListDetailBinding binding;
    private SessionViewModel sessionViewModel;
    private final ShoppingListRepository repository = new ShoppingListRepository();
    private final CatalogRepository catalogRepository = new CatalogRepository();

    private String listId;
    @Nullable
    private ShoppingList currentList;
    private List<Ingredient> catalogIngredients = new ArrayList<>();
    private ShoppingItemAdapter adapter;
    private boolean suppressSwitchCallback = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentShoppingListDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionViewModel = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);

        if (getArguments() != null) {
            listId = getArguments().getString("listId", "");
        }

        binding.rvShoppingItems.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ShoppingItemAdapter(new ShoppingItemAdapter.Listener() {
            @Override
            public void onTogglePurchased(ShoppingListItem item, boolean purchased) {
                if (currentList == null || currentList.isArchived()) return;
                item.setPurchased(purchased);
                persistCurrentList(true);
            }

            @Override
            public void onEditItem(ShoppingListItem item) {
                if (currentList == null || currentList.isArchived()) return;
                openEditItemQtyDialog(item);
            }

            @Override
            public void onDeleteItem(ShoppingListItem item) {
                if (currentList == null || currentList.isArchived()) return;
                currentList.getItems().remove(item);
                persistCurrentList(false);
            }
        });
        binding.rvShoppingItems.setAdapter(adapter);

        binding.btnAddShoppingItem.setOnClickListener(v -> openAddItemFromCatalogDialog());
        binding.btnScanBarcodeShopping.setOnClickListener(v -> {
            if (currentList == null) return;
            Bundle args = new Bundle();
            args.putString("targetMode", BarcodeScannerFragment.TARGET_SHOPPING);
            args.putString("shoppingListId", currentList.getId());
            Navigation.findNavController(v).navigate(R.id.barcodeScannerFragment, args);
        });
        binding.btnMarkAllPurchased.setOnClickListener(v -> markAllPurchased());
        binding.btnSetReminder.setOnClickListener(v -> pickReminderDateTime());
        binding.btnArchiveNow.setOnClickListener(v -> archiveManually());

        binding.btnCloneArchived.setOnClickListener(v -> cloneArchived());
        binding.btnReactivateArchived.setOnClickListener(v -> reactivateArchived());

        binding.switchPermanentList.setOnCheckedChangeListener((btn, isChecked) -> {
            if (suppressSwitchCallback || currentList == null || currentList.isArchived()) return;
            currentList.setPermanent(isChecked);
            persistCurrentList(false);
        });

        catalogRepository.getIngredients(requireContext(), new ResultCallback<List<Ingredient>>() {
            @Override
            public void onSuccess(List<Ingredient> data) {
                if (isAdded()) {
                    requireActivity().runOnUiThread(() -> catalogIngredients = data);
                }
            }

            @Override
            public void onError(String message) {}
        });

        loadList();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadList();
    }

    private void loadList() {
        User current = sessionViewModel.getCurrentUser().getValue();
        if (current == null || TextUtils.isEmpty(listId)) return;

        repository.getListById(current.getUid(), listId, new ResultCallback<ShoppingList>() {
            @Override
            public void onSuccess(ShoppingList data) {
                if (!isAdded() || binding == null) return;
                currentList = data;
                bindList(data);
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) return;
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                Navigation.findNavController(binding.getRoot()).navigateUp();
            }
        });
    }

    private void bindList(ShoppingList list) {
        binding.tvDetailListName.setText(list.getName());

        SimpleDateFormat dfDate = new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());
        SimpleDateFormat dfDateTime = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());
        String meta = "Kreirano: " + dfDate.format(new Date(list.getCreatedAt()));
        if (list.getPlannedDateTimeMillis() != null) {
            meta += " • Podsetnik: " + dfDateTime.format(new Date(list.getPlannedDateTimeMillis()));
        }
        if (list.isArchived()) {
            meta += " • ARHIVIRANA";
        }
        binding.tvDetailListMeta.setText(meta);

        suppressSwitchCallback = true;
        binding.switchPermanentList.setChecked(list.isPermanent());
        binding.switchPermanentList.setEnabled(!list.isArchived());
        suppressSwitchCallback = false;

        binding.layoutActiveControls.setVisibility(list.isArchived() ? View.GONE : View.VISIBLE);
        binding.layoutArchivedControls.setVisibility(list.isArchived() ? View.VISIBLE : View.GONE);

        adapter.setReadOnly(list.isArchived());
        adapter.submitList(list.getItems());
        binding.tvItemsEmpty.setVisibility(list.getItems().isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void persistCurrentList(boolean notifyIfAutoArchived) {
        if (currentList == null) return;
        repository.saveList(requireContext(), currentList, new ResultCallback<ShoppingListRepository.SaveResult>() {
            @Override
            public void onSuccess(ShoppingListRepository.SaveResult res) {
                if (!isAdded() || binding == null) return;
                currentList = res.list;
                bindList(res.list);
                if (notifyIfAutoArchived && res.autoArchived) {
                    Toast.makeText(requireContext(),
                            "Sve namirnice su kupljene — lista je automatski arhivirana!",
                            Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onError(String message) {
                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void markAllPurchased() {
        if (currentList == null || currentList.getItems().isEmpty()) {
            Toast.makeText(requireContext(), "Lista je prazna.", Toast.LENGTH_SHORT).show();
            return;
        }
        for (ShoppingListItem item : currentList.getItems()) {
            item.setPurchased(true);
        }
        persistCurrentList(true);
    }

    private void archiveManually() {
        if (currentList == null) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Ručno arhiviranje")
                .setMessage("Premestiti listu \"" + currentList.getName() + "\" u arhivu?")
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Arhiviraj", (d, w) -> {
                    currentList.setArchived(true);
                    persistCurrentList(false);
                    Toast.makeText(requireContext(), "Lista je arhivirana.", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void pickReminderDateTime() {
        if (currentList == null) return;
        Calendar now = Calendar.getInstance();
        new DatePickerDialog(requireContext(), (dp, y, m, d) -> {
            new TimePickerDialog(requireContext(), (tp, hour, min) -> {
                Calendar chosen = Calendar.getInstance();
                chosen.set(y, m, d, hour, min, 0);
                currentList.setPlannedDateTimeMillis(chosen.getTimeInMillis());
                persistCurrentList(false);
                Toast.makeText(requireContext(), "Podsetnik za kupovinu je zakazan!", Toast.LENGTH_SHORT).show();
            }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), true).show();
        }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void cloneArchived() {
        if (currentList == null) return;
        repository.cloneFromArchived(requireContext(), currentList, currentList.getName() + " (nova)",
                new ResultCallback<ShoppingListRepository.SaveResult>() {
                    @Override
                    public void onSuccess(ShoppingListRepository.SaveResult data) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(),
                                "Nova aktivna lista \"" + data.list.getName() + "\" je kreirana!",
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String message) {
                        if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void reactivateArchived() {
        if (currentList == null) return;
        repository.reactivateList(requireContext(), currentList, new ResultCallback<ShoppingListRepository.SaveResult>() {
            @Override
            public void onSuccess(ShoppingListRepository.SaveResult data) {
                if (!isAdded() || binding == null) return;
                currentList = data.list;
                bindList(data.list);
                Toast.makeText(requireContext(), "Lista je ponovo aktivirana!", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String message) {
                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openAddItemFromCatalogDialog() {
        if (currentList == null) return;
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_add_recipe_ingredient, null);

        TextInputEditText etSearch = dialogView.findViewById(R.id.etSearchIngredient);
        ListView lvCatalog = dialogView.findViewById(R.id.lvCatalogIngredients);
        TextView tvSelected = dialogView.findViewById(R.id.tvSelectedIngredient);
        TextInputEditText etQty = dialogView.findViewById(R.id.etQuantity);
        TextInputEditText etUnit = dialogView.findViewById(R.id.etUnit);
        dialogView.findViewById(R.id.etQuantityNote).setVisibility(View.GONE);

        List<Ingredient> filtered = new ArrayList<>(catalogIngredients);
        final Ingredient[] picked = new Ingredient[1];

        ArrayAdapter<Ingredient> catAdapter = new ArrayAdapter<Ingredient>(
                requireContext(), android.R.layout.simple_list_item_1, filtered) {
            @NonNull
            @Override
            public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                TextView tv = (TextView) super.getView(position, convertView, parent);
                Ingredient ing = getItem(position);
                if (ing != null) {
                    tv.setText(ing.getName() + " (" + ing.getCategoryName() + ")");
                    if (ing.isBranded()) {
                        tv.setTextColor(ContextCompat.getColor(getContext(), R.color.branded_ingredient_text));
                        tv.setTypeface(null, Typeface.BOLD);
                    } else {
                        tv.setTextColor(ContextCompat.getColor(getContext(), R.color.md_theme_onSurface));
                        tv.setTypeface(null, Typeface.NORMAL);
                    }
                }
                return tv;
            }
        };
        lvCatalog.setAdapter(catAdapter);
        lvCatalog.setOnItemClickListener((p, v, pos, id) -> {
            picked[0] = filtered.get(pos);
            tvSelected.setText("Izabrano: " + picked[0].getName());
            etUnit.setText(picked[0].getDefaultUnit());
            if (TextUtils.isEmpty(etQty.getText())) etQty.setText("1");
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s != null ? s.toString().trim().toLowerCase() : "";
                filtered.clear();
                for (Ingredient ing : catalogIngredients) {
                    if (ing.getNameLower().contains(q)) filtered.add(ing);
                }
                catAdapter.notifyDataSetChanged();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Dodaj namirnicu na listu")
                .setView(dialogView)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Dodaj", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            ok.setOnClickListener(v -> {
                if (picked[0] == null) {
                    Toast.makeText(requireContext(), "Izaberite namirnicu.", Toast.LENGTH_SHORT).show();
                    return;
                }
                Double qty = null;
                String qStr = etQty.getText() != null ? etQty.getText().toString().trim() : "";
                if (!TextUtils.isEmpty(qStr)) {
                    try {
                        qty = Double.parseDouble(qStr);
                    } catch (NumberFormatException e) {
                        Toast.makeText(requireContext(), "Neispravna količina.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                }
                String unit = etUnit.getText() != null ? etUnit.getText().toString().trim() : picked[0].getDefaultUnit();

                ShoppingListItem item = new ShoppingListItem();
                item.setItemId(UUID.randomUUID().toString());
                item.setIngredientId(picked[0].getId());
                item.setIngredientName(picked[0].getName());
                item.setIngredientType(picked[0].getType());
                item.setBrand(picked[0].getBrand());
                item.setBarcode(picked[0].getBarcode());
                item.setQuantity(qty);
                item.setUnit(unit);
                item.setPurchased(false);

                ShoppingListRepository.mergeItemsIntoList(currentList, Collections.singletonList(item));
                persistCurrentList(false);
                dialog.dismiss();
            });
        });

        dialog.show();
    }

    private void openEditItemQtyDialog(ShoppingListItem item) {
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, pad);

        EditText etQty = new EditText(requireContext());
        etQty.setHint("Količina");
        etQty.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (item.getQuantity() != null) etQty.setText(RecipeScalingCalculator.formatQuantity(item.getQuantity()));
        box.addView(etQty);

        EditText etUnit = new EditText(requireContext());
        etUnit.setHint("Merna jedinica (g, ml, kom...)");
        if (item.getUnit() != null) etUnit.setText(item.getUnit());
        box.addView(etUnit);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Izmeni: " + item.getIngredientName())
                .setView(box)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_save, (d, w) -> {
                    String qStr = etQty.getText().toString().trim();
                    if (!TextUtils.isEmpty(qStr)) {
                        try {
                            item.setQuantity(Double.parseDouble(qStr));
                        } catch (NumberFormatException ignored) {
                        }
                    } else {
                        item.setQuantity(null);
                    }
                    item.setUnit(etUnit.getText().toString().trim());
                    persistCurrentList(false);
                })
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private static class ShoppingItemAdapter extends RecyclerView.Adapter<ShoppingItemAdapter.VH> {
        interface Listener {
            void onTogglePurchased(ShoppingListItem item, boolean purchased);
            void onEditItem(ShoppingListItem item);
            void onDeleteItem(ShoppingListItem item);
        }

        private final List<ShoppingListItem> items = new ArrayList<>();
        private final Listener listener;
        private boolean readOnly = false;

        ShoppingItemAdapter(Listener listener) {
            this.listener = listener;
        }

        void setReadOnly(boolean readOnly) {
            this.readOnly = readOnly;
        }

        void submitList(List<ShoppingListItem> data) {
            items.clear();
            if (data != null) items.addAll(data);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemShoppingItemBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            ShoppingListItem item = items.get(position);
            ItemShoppingItemBinding b = holder.binding;

            String label = item.getIngredientName();
            if (item.isBranded() && !TextUtils.isEmpty(item.getBrand())) {
                label += " [" + item.getBrand() + "]";
            }
            b.tvShoppingItemName.setText(label);
            b.tvShoppingItemName.setTextColor(ContextCompat.getColor(
                    b.getRoot().getContext(),
                    item.isBranded() ? R.color.branded_ingredient_text : R.color.md_theme_onSurface
            ));

            if (item.isPurchased()) {
                b.tvShoppingItemName.setPaintFlags(b.tvShoppingItemName.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            } else {
                b.tvShoppingItemName.setPaintFlags(b.tvShoppingItemName.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
            }

            String qtyText = item.getQuantity() != null
                    ? (RecipeScalingCalculator.formatQuantity(item.getQuantity())
                    + (!TextUtils.isEmpty(item.getUnit()) ? " " + item.getUnit() : ""))
                    : "po potrebi";
            b.tvShoppingItemQty.setText(qtyText);

            b.cbPurchased.setOnCheckedChangeListener(null);
            b.cbPurchased.setChecked(item.isPurchased());
            b.cbPurchased.setEnabled(!readOnly);
            b.cbPurchased.setOnCheckedChangeListener((cb, checked) -> listener.onTogglePurchased(item, checked));

            b.btnEditShoppingItem.setVisibility(readOnly ? View.GONE : View.VISIBLE);
            b.btnDeleteShoppingItem.setVisibility(readOnly ? View.GONE : View.VISIBLE);
            b.btnEditShoppingItem.setOnClickListener(v -> listener.onEditItem(item));
            b.btnDeleteShoppingItem.setOnClickListener(v -> listener.onDeleteItem(item));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final ItemShoppingItemBinding binding;

            VH(ItemShoppingItemBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }
}
