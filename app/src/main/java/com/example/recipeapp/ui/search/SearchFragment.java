package com.example.recipeapp.ui.search;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.recipeapp.R;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.local.AppDatabase;
import com.example.recipeapp.data.local.entity.PantryItemEntity;
import com.example.recipeapp.data.repository.CatalogRepository;
import com.example.recipeapp.data.repository.RecipeRepository;
import com.example.recipeapp.data.repository.UserRepository;
import com.example.recipeapp.databinding.FragmentSearchBinding;
import com.example.recipeapp.domain.model.Ingredient;
import com.example.recipeapp.domain.model.LookupItem;
import com.example.recipeapp.domain.model.PreparationStep;
import com.example.recipeapp.domain.model.Recipe;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.domain.usecase.RecipeSearchEngine;
import com.example.recipeapp.domain.usecase.RecipeSearchFilter;
import com.example.recipeapp.ui.auth.SessionViewModel;
import com.example.recipeapp.ui.profile.RecipeListAdapter;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Osnovna i napredna pretraga recepata + pretraga na osnovu dostupnih namirnica (tačke 6 i 6.1).
 */
public class SearchFragment extends Fragment {
    private static final String OPTION_ALL = "Svi";
    private static final String UNIT_MIN = "min";
    private static final String UNIT_HOURS = "sati";

    private FragmentSearchBinding binding;
    private SessionViewModel sessionViewModel;
    private final RecipeRepository recipeRepository = new RecipeRepository();
    private final CatalogRepository catalogRepository = new CatalogRepository();
    private final UserRepository userRepository = new UserRepository();

    private RecipeListAdapter adapter;
    private final RecipeSearchFilter filter = new RecipeSearchFilter();
    private List<Recipe> allRecipes = new ArrayList<>();

    private List<LookupItem> mealTypes = new ArrayList<>();
    private List<LookupItem> dishTypes = new ArrayList<>();
    private List<LookupItem> dietTypes = new ArrayList<>();
    private List<LookupItem> allergens = new ArrayList<>();
    private List<Ingredient> catalogIngredients = new ArrayList<>();
    private final Map<String, String> lookupNames = new HashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSearchBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionViewModel = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);

        binding.rvSearchResults.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new RecipeListAdapter(new RecipeListAdapter.Listener() {
            @Override
            public void onRecipeClick(Recipe recipe) {
                Bundle args = new Bundle();
                args.putString("recipeId", recipe.getId());
                Navigation.findNavController(requireView()).navigate(R.id.recipeDetailFragment, args);
            }

            @Override
            public void onFavoriteToggle(Recipe recipe, boolean currentlyFavorite) {
                toggleFavorite(recipe, currentlyFavorite);
            }
        });
        binding.rvSearchResults.setAdapter(adapter);

        sessionViewModel.getCurrentUser().observe(getViewLifecycleOwner(), user -> {
            if (user != null) {
                adapter.setFavoriteIds(user.getFavoriteRecipeIds());
                adapter.setShowFavoriteButton(true);
            } else {
                adapter.setFavoriteIds(null);
                adapter.setShowFavoriteButton(false);
            }
        });

        binding.etSearchQuery.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter.query = s != null ? s.toString() : "";
                applySearch();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        binding.btnOpenFilters.setOnClickListener(v -> openFiltersDialog());
        binding.btnSearchByIngredients.setOnClickListener(v -> openIngredientsSearchDialog());
        binding.btnResetFilters.setOnClickListener(v -> {
            filter.clearAllFilters();
            applySearch();
        });
        binding.swipeRefresh.setOnRefreshListener(this::loadAllData);

        loadCatalogs();
        loadAllData();
    }

    private void loadCatalogs() {
        catalogRepository.getMealTypes(new ResultCallback<List<LookupItem>>() {
            @Override
            public void onSuccess(List<LookupItem> data) {
                mealTypes = data;
                for (LookupItem i : data) lookupNames.put(i.getId(), i.getName());
            }

            @Override
            public void onError(String message) {}
        });
        catalogRepository.getDishTypes(new ResultCallback<List<LookupItem>>() {
            @Override
            public void onSuccess(List<LookupItem> data) {
                dishTypes = data;
                for (LookupItem i : data) lookupNames.put(i.getId(), i.getName());
            }

            @Override
            public void onError(String message) {}
        });
        catalogRepository.getDietTypes(new ResultCallback<List<LookupItem>>() {
            @Override
            public void onSuccess(List<LookupItem> data) {
                dietTypes = data;
                for (LookupItem i : data) lookupNames.put(i.getId(), i.getName());
            }

            @Override
            public void onError(String message) {}
        });
        catalogRepository.getAllergens(new ResultCallback<List<LookupItem>>() {
            @Override
            public void onSuccess(List<LookupItem> data) {
                allergens = data;
                for (LookupItem i : data) lookupNames.put(i.getId(), i.getName());
            }

            @Override
            public void onError(String message) {}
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
    }

    private void loadAllData() {
        binding.swipeRefresh.setRefreshing(true);
        recipeRepository.getAllRecipes(new ResultCallback<List<Recipe>>() {
            @Override
            public void onSuccess(List<Recipe> data) {
                if (!isAdded() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                allRecipes = data;
                applySearch();
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void applySearch() {
        if (binding == null) return;
        RecipeSearchEngine.SearchResult result = RecipeSearchEngine.search(allRecipes, filter);
        adapter.setMissingCounts(filter.filterByIngredients ? result.missingCounts : null);
        adapter.submitList(result.recipes);

        binding.tvResultCount.setText("Pronađeno recepata: " + result.recipes.size());
        binding.tvEmptyResults.setVisibility(result.recipes.isEmpty() ? View.VISIBLE : View.GONE);
        updateActiveFiltersSummary();
    }

    private void updateActiveFiltersSummary() {
        if (!filter.hasActiveFilters()) {
            binding.layoutActiveFilters.setVisibility(View.GONE);
            return;
        }
        List<String> parts = new ArrayList<>();
        if (!TextUtils.isEmpty(filter.mealTypeId)) parts.add(lookupNames.getOrDefault(filter.mealTypeId, "Obrok"));
        if (!TextUtils.isEmpty(filter.dishTypeId)) parts.add(lookupNames.getOrDefault(filter.dishTypeId, "Jelo"));
        if (!TextUtils.isEmpty(filter.dietTypeId)) parts.add(lookupNames.getOrDefault(filter.dietTypeId, "Ishrana"));
        if (!TextUtils.isEmpty(filter.prepType)) parts.add(filter.prepType);
        if (filter.minPrepMinutes != null || filter.maxPrepMinutes != null) {
            String minStr = filter.minPrepMinutes != null ? (filter.minPrepMinutes + " min") : "0";
            String maxStr = filter.maxPrepMinutes != null ? (filter.maxPrepMinutes + " min") : "∞";
            parts.add("Vreme: " + minStr + " – " + maxStr);
        }
        if (!filter.excludedAllergenIds.isEmpty()) {
            List<String> ex = new ArrayList<>();
            for (String id : filter.excludedAllergenIds) {
                ex.add(lookupNames.getOrDefault(id, id));
            }
            parts.add("Bez: " + TextUtils.join(", ", ex));
        }
        if (filter.filterByIngredients) {
            parts.add("Namirnice (" + filter.availableIngredientIds.size()
                    + ", max nedostaje " + filter.maxMissingIngredients + ")");
        }

        binding.layoutActiveFilters.setVisibility(View.VISIBLE);
        binding.tvActiveFiltersSummary.setText(TextUtils.join(" • ", parts));
    }

    // --- Dialog 1: Napredni kombinovani filteri (tačka 6) ---

    private void openFiltersDialog() {
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_search_filters, null);

        AutoCompleteTextView actvMeal = view.findViewById(R.id.actvFilterMealType);
        AutoCompleteTextView actvDish = view.findViewById(R.id.actvFilterDishType);
        AutoCompleteTextView actvDiet = view.findViewById(R.id.actvFilterDietType);
        AutoCompleteTextView actvPrep = view.findViewById(R.id.actvFilterPrepType);
        TextInputEditText etMinTime = view.findViewById(R.id.etMinTime);
        TextInputEditText etMaxTime = view.findViewById(R.id.etMaxTime);
        AutoCompleteTextView actvMinUnit = view.findViewById(R.id.actvMinTimeUnit);
        AutoCompleteTextView actvMaxUnit = view.findViewById(R.id.actvMaxTimeUnit);
        ChipGroup chipGroupAllergens = view.findViewById(R.id.chipGroupExcludeAllergens);

        final String[] selMealId = {filter.mealTypeId};
        final String[] selDishId = {filter.dishTypeId};
        final String[] selDietId = {filter.dietTypeId};
        final String[] selPrep = {filter.prepType};

        setupLookupDropdown(actvMeal, mealTypes, filter.mealTypeId, id -> selMealId[0] = id);
        setupLookupDropdown(actvDish, dishTypes, filter.dishTypeId, id -> selDishId[0] = id);
        setupLookupDropdown(actvDiet, dietTypes, filter.dietTypeId, id -> selDietId[0] = id);

        List<String> prepOptions = new ArrayList<>();
        prepOptions.add(OPTION_ALL);
        prepOptions.addAll(PreparationStep.ALL_PREP_TYPES);
        actvPrep.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, prepOptions));
        actvPrep.setText(!TextUtils.isEmpty(filter.prepType) ? filter.prepType : OPTION_ALL, false);
        actvPrep.setOnItemClickListener((p, v, pos, id) ->
                selPrep[0] = pos == 0 ? null : prepOptions.get(pos));

        String[] units = new String[]{UNIT_MIN, UNIT_HOURS};
        actvMinUnit.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, units));
        actvMaxUnit.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, units));
        actvMinUnit.setText(UNIT_MIN, false);
        actvMaxUnit.setText(UNIT_MIN, false);

        if (filter.minPrepMinutes != null) etMinTime.setText(String.valueOf(filter.minPrepMinutes));
        if (filter.maxPrepMinutes != null) etMaxTime.setText(String.valueOf(filter.maxPrepMinutes));

        Set<String> tempExcluded = new HashSet<>(filter.excludedAllergenIds);
        for (LookupItem al : allergens) {
            Chip chip = new Chip(requireContext());
            chip.setText("Bez: " + al.getName());
            chip.setCheckable(true);
            chip.setChecked(tempExcluded.contains(al.getId()));
            chip.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) tempExcluded.add(al.getId());
                else tempExcluded.remove(al.getId());
            });
            chipGroupAllergens.addView(chip);
        }

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Napredni filteri recepata")
                .setView(view)
                .setNeutralButton("Očisti", (d, w) -> {
                    filter.mealTypeId = null;
                    filter.dishTypeId = null;
                    filter.dietTypeId = null;
                    filter.prepType = null;
                    filter.minPrepMinutes = null;
                    filter.maxPrepMinutes = null;
                    filter.excludedAllergenIds.clear();
                    applySearch();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Primeni", (d, w) -> {
                    filter.mealTypeId = selMealId[0];
                    filter.dishTypeId = selDishId[0];
                    filter.dietTypeId = selDietId[0];
                    filter.prepType = selPrep[0];

                    filter.minPrepMinutes = parseTimeToMinutes(etMinTime, actvMinUnit);
                    filter.maxPrepMinutes = parseTimeToMinutes(etMaxTime, actvMaxUnit);

                    filter.excludedAllergenIds.clear();
                    filter.excludedAllergenIds.addAll(tempExcluded);
                    applySearch();
                })
                .show();
    }

    private interface OnIdPicked {
        void onPicked(@Nullable String id);
    }

    private void setupLookupDropdown(AutoCompleteTextView view, List<LookupItem> items,
                                     @Nullable String currentId, OnIdPicked listener) {
        List<LookupItem> list = new ArrayList<>();
        list.add(new LookupItem(null, OPTION_ALL));
        list.addAll(items);

        view.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, list));
        String currentLabel = OPTION_ALL;
        for (LookupItem item : items) {
            if (item.getId() != null && item.getId().equals(currentId)) {
                currentLabel = item.getName();
                break;
            }
        }
        view.setText(currentLabel, false);
        view.setOnItemClickListener((p, v, pos, id) -> listener.onPicked(list.get(pos).getId()));
    }

    @Nullable
    private Integer parseTimeToMinutes(TextInputEditText et, AutoCompleteTextView unitView) {
        String txt = et.getText() != null ? et.getText().toString().trim() : "";
        if (TextUtils.isEmpty(txt)) return null;
        try {
            int val = Integer.parseInt(txt);
            if (val < 0) return null;
            String unit = unitView.getText() != null ? unitView.getText().toString() : UNIT_MIN;
            return UNIT_HOURS.equals(unit) ? val * 60 : val;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // --- Dialog 2: Pretraga po dostupnim namirnicama (tačka 6.1) ---

    private void openIngredientsSearchDialog() {
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_pantry_search, null);

        RadioGroup rgSource = view.findViewById(R.id.rgIngredientSource);
        RadioButton rbManual = view.findViewById(R.id.rbManualPick);
        RadioButton rbPantry = view.findViewById(R.id.rbFromPantry);
        TextView tvMaxMissing = view.findViewById(R.id.tvMaxMissing);
        View btnMinus = view.findViewById(R.id.btnMissingMinus);
        View btnPlus = view.findViewById(R.id.btnMissingPlus);

        LinearLayout layoutManual = view.findViewById(R.id.layoutManualPanel);
        LinearLayout layoutPantry = view.findViewById(R.id.layoutPantryPanel);
        TextInputEditText etFilterName = view.findViewById(R.id.etFilterCatalogName);
        ListView lvManual = view.findViewById(R.id.lvManualIngredients);
        TextView tvManualCount = view.findViewById(R.id.tvManualSelectedCount);

        TextView tvPantryInfo = view.findViewById(R.id.tvPantryInfo);
        View btnQuickAddPantry = view.findViewById(R.id.btnQuickAddToPantry);
        ListView lvPantry = view.findViewById(R.id.lvPantryPreview);

        final int[] maxMissing = {filter.maxMissingIngredients};
        tvMaxMissing.setText(String.valueOf(maxMissing[0]));
        btnMinus.setOnClickListener(v -> {
            if (maxMissing[0] > 0) {
                maxMissing[0]--;
                tvMaxMissing.setText(String.valueOf(maxMissing[0]));
            }
        });
        btnPlus.setOnClickListener(v -> {
            if (maxMissing[0] < 20) {
                maxMissing[0]++;
                tvMaxMissing.setText(String.valueOf(maxMissing[0]));
            }
        });

        // 1. Ručni izbor iz predefinisane liste sa filterom po nazivu
        Set<String> manualIds = new HashSet<>(filter.availableIngredientIds);
        List<Ingredient> displayedCatalog = new ArrayList<>(catalogIngredients);
        tvManualCount.setText("Izabrano namirnica: " + manualIds.size());

        ArrayAdapter<Ingredient> manualAdapter = new ArrayAdapter<Ingredient>(
                requireContext(), android.R.layout.simple_list_item_multiple_choice, displayedCatalog) {
            @NonNull
            @Override
            public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                TextView tv = (TextView) super.getView(position, convertView, parent);
                Ingredient ing = getItem(position);
                if (ing != null) {
                    tv.setText(ing.getName() + (ing.isBranded() && ing.getBrand() != null ? " [" + ing.getBrand() + "]" : ""));
                    if (ing.isBranded()) {
                        tv.setTextColor(ContextCompat.getColor(getContext(), R.color.branded_ingredient_text));
                        tv.setTypeface(null, Typeface.BOLD);
                    } else {
                        tv.setTextColor(ContextCompat.getColor(getContext(), R.color.md_theme_onSurface));
                        tv.setTypeface(null, Typeface.NORMAL);
                    }
                    lvManual.setItemChecked(position, manualIds.contains(ing.getId()));
                }
                return tv;
            }
        };
        lvManual.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        lvManual.setAdapter(manualAdapter);

        lvManual.setOnItemClickListener((parent, v, pos, id) -> {
            Ingredient clicked = displayedCatalog.get(pos);
            if (manualIds.contains(clicked.getId())) {
                manualIds.remove(clicked.getId());
            } else {
                manualIds.add(clicked.getId());
            }
            tvManualCount.setText("Izabrano namirnica: " + manualIds.size());
        });

        etFilterName.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s != null ? s.toString().trim().toLowerCase() : "";
                displayedCatalog.clear();
                for (Ingredient ing : catalogIngredients) {
                    if (ing.getNameLower().contains(q)
                            || (ing.getBrand() != null && ing.getBrand().toLowerCase().contains(q))) {
                        displayedCatalog.add(ing);
                    }
                }
                manualAdapter.notifyDataSetChanged();
                for (int i = 0; i < displayedCatalog.size(); i++) {
                    lvManual.setItemChecked(i, manualIds.contains(displayedCatalog.get(i).getId()));
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // 2. Iz korisnikove evidencije namirnica (sa uvidom i mogućnošću editovanja)
        User currentUser = sessionViewModel.getCurrentUser().getValue();
        String uid = currentUser != null ? currentUser.getUid() : "local_guest";
        List<PantryItemEntity> pantryItems = new ArrayList<>();
        ArrayAdapter<String> pantryAdapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_list_item_1, new ArrayList<>());
        lvPantry.setAdapter(pantryAdapter);

        Runnable reloadPantry = () -> AppDatabase.IO_EXECUTOR.execute(() -> {
            List<PantryItemEntity> rows = AppDatabase.getInstance(requireContext())
                    .pantryDao().getActiveForUserSync(uid);
            if (!isAdded()) return;
            requireActivity().runOnUiThread(() -> {
                pantryItems.clear();
                pantryItems.addAll(rows);
                pantryAdapter.clear();
                for (PantryItemEntity e : rows) {
                    String qty = e.quantity != null ? (" — " + e.quantity + " " + (e.unit != null ? e.unit : "")) : "";
                    pantryAdapter.add(e.ingredientName + qty);
                }
                pantryAdapter.notifyDataSetChanged();
                tvPantryInfo.setText("U evidenciji namirnica (" + rows.size() + "):");
            });
        });
        reloadPantry.run();

        lvPantry.setOnItemClickListener((p, v, pos, id) -> {
            if (pos < 0 || pos >= pantryItems.size()) return;
            PantryItemEntity item = pantryItems.get(pos);
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Ukloni iz evidencije?")
                    .setMessage("Ukloniti \"" + item.ingredientName + "\" iz vaše evidencije namirnica?")
                    .setNegativeButton(R.string.btn_cancel, null)
                    .setPositiveButton("Ukloni", (d, w) -> AppDatabase.IO_EXECUTOR.execute(() -> {
                        item.syncStatus = PantryItemEntity.SYNC_PENDING_DELETE;
                        item.lastModifiedAt = System.currentTimeMillis();
                        AppDatabase.getInstance(requireContext()).pantryDao().upsert(item);
                        reloadPantry.run();
                    }))
                    .show();
        });

        btnQuickAddPantry.setOnClickListener(v -> showQuickAddPantryItemPicker(uid, reloadPantry));

        rgSource.setOnCheckedChangeListener((group, checkedId) -> {
            boolean isManual = (checkedId == R.id.rbManualPick);
            layoutManual.setVisibility(isManual ? View.VISIBLE : View.GONE);
            layoutPantry.setVisibility(isManual ? View.GONE : View.VISIBLE);
        });

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Pretraga po dostupnim namirnicama")
                .setView(view)
                .setNeutralButton("Isključi", (d, w) -> {
                    filter.filterByIngredients = false;
                    filter.availableIngredientIds.clear();
                    filter.availableIngredientNamesLower.clear();
                    applySearch();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Primeni", (d, w) -> {
                    filter.availableIngredientIds.clear();
                    filter.availableIngredientNamesLower.clear();
                    filter.maxMissingIngredients = maxMissing[0];

                    if (rbManual.isChecked()) {
                        for (Ingredient ing : catalogIngredients) {
                            if (manualIds.contains(ing.getId())) {
                                filter.availableIngredientIds.add(ing.getId());
                                filter.availableIngredientNamesLower.add(ing.getNameLower());
                            }
                        }
                    } else if (rbPantry.isChecked()) {
                        for (PantryItemEntity pItem : pantryItems) {
                            if (!TextUtils.isEmpty(pItem.ingredientId)) {
                                filter.availableIngredientIds.add(pItem.ingredientId);
                            }
                            if (!TextUtils.isEmpty(pItem.ingredientName)) {
                                filter.availableIngredientNamesLower.add(pItem.ingredientName.trim().toLowerCase());
                            }
                        }
                    }
                    filter.filterByIngredients = true;
                    applySearch();
                })
                .show();
    }

    private void showQuickAddPantryItemPicker(String uid, Runnable onAdded) {
        String[] names = new String[catalogIngredients.size()];
        for (int i = 0; i < catalogIngredients.size(); i++) {
            names[i] = catalogIngredients.get(i).getName();
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Brzo dodaj namirnicu u evidenciju")
                .setItems(names, (d, which) -> {
                    Ingredient chosen = catalogIngredients.get(which);
                    PantryItemEntity entity = new PantryItemEntity();
                    entity.id = UUID.randomUUID().toString();
                    entity.userId = uid;
                    entity.ingredientId = chosen.getId();
                    entity.ingredientName = chosen.getName();
                    entity.ingredientType = chosen.getType();
                    entity.brand = chosen.getBrand();
                    entity.barcode = chosen.getBarcode();
                    entity.unit = chosen.getDefaultUnit();
                    entity.lastModifiedAt = System.currentTimeMillis();
                    entity.syncStatus = PantryItemEntity.SYNC_PENDING_UPSERT;
                    AppDatabase.IO_EXECUTOR.execute(() -> {
                        AppDatabase.getInstance(requireContext()).pantryDao().upsert(entity);
                        onAdded.run();
                    });
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void toggleFavorite(Recipe recipe, boolean currentlyFavorite) {
        User current = sessionViewModel.getCurrentUser().getValue();
        if (current == null) {
            Toast.makeText(requireContext(), "Prijavite se za omiljene recepte.", Toast.LENGTH_SHORT).show();
            return;
        }
        boolean next = !currentlyFavorite;
        userRepository.setFavoriteRecipe(current.getUid(), recipe.getId(), next, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                if (!isAdded()) return;
                List<String> updated = new ArrayList<>(current.getFavoriteRecipeIds());
                if (next) {
                    if (!updated.contains(recipe.getId())) updated.add(recipe.getId());
                } else {
                    updated.remove(recipe.getId());
                }
                current.setFavoriteRecipeIds(updated);
                sessionViewModel.setCurrentUser(current);
            }

            @Override
            public void onError(String message) {
                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
