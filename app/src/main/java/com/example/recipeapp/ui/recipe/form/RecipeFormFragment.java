package com.example.recipeapp.ui.recipe.form;

import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.recipeapp.R;
import com.example.recipeapp.core.util.ImageUtils;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.local.AppDatabase;
import com.example.recipeapp.data.repository.CatalogRepository;
import com.example.recipeapp.data.repository.RecipeRepository;
import com.example.recipeapp.databinding.FragmentRecipeFormBinding;
import com.example.recipeapp.domain.model.Ingredient;
import com.example.recipeapp.domain.model.LookupItem;
import com.example.recipeapp.domain.model.PreparationStep;
import com.example.recipeapp.domain.model.Recipe;
import com.example.recipeapp.domain.model.RecipeIngredient;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.domain.usecase.AllergenResolver;
import com.example.recipeapp.domain.usecase.RecipeScalingCalculator;
import com.example.recipeapp.ui.auth.SessionViewModel;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Forma za kreiranje, izmenu (sa potvrdom) i modifikaciju/fork recepta (tačke 3, 3.1, 5).
 */
public class RecipeFormFragment extends Fragment {
    public static final String MODE_CREATE = "CREATE";
    public static final String MODE_EDIT = "EDIT";
    public static final String MODE_FORK = "FORK";

    private FragmentRecipeFormBinding binding;
    private SessionViewModel sessionViewModel;
    private final RecipeRepository recipeRepository = new RecipeRepository();
    private final CatalogRepository catalogRepository = new CatalogRepository();

    private String mode = MODE_CREATE;
    @Nullable
    private String sourceRecipeId;
    @Nullable
    private Recipe loadedSourceRecipe;

    private List<LookupItem> mealTypes = new ArrayList<>();
    private List<LookupItem> dishTypes = new ArrayList<>();
    private List<LookupItem> dietTypes = new ArrayList<>();
    private List<Ingredient> catalogIngredients = new ArrayList<>();
    private final Map<String, String> allergenNameMap = CatalogRepository.buildDefaultAllergenNameMap();

    @Nullable
    private LookupItem selectedMealType;
    @Nullable
    private LookupItem selectedDishType;
    @Nullable
    private LookupItem selectedDietType;

    @Nullable
    private String mainPhotoDataUri;
    private final List<String> extraPhotoDataUris = new ArrayList<>();
    private final List<RecipeIngredient> recipeIngredients = new ArrayList<>();
    private final List<PreparationStep> steps = new ArrayList<>();

    // Pending image target: 0 = main, 1 = extra, 2 = step photo
    private int pendingImageTarget = 0;
    @Nullable
    private List<String> pendingStepPhotoList;
    @Nullable
    private TextView pendingStepPhotoCounterView;

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::onImagePicked);

    private final ActivityResultLauncher<String> pickVideoLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::onVideoPicked);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentRecipeFormBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionViewModel = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);

        User currentUser = sessionViewModel.getCurrentUser().getValue();
        if (currentUser == null) {
            Toast.makeText(requireContext(), "Prijavite se da biste kreirali ili izmenili recept.", Toast.LENGTH_SHORT).show();
            Navigation.findNavController(view).navigate(R.id.loginFragment);
            return;
        }

        if (getArguments() != null) {
            mode = getArguments().getString("mode", MODE_CREATE);
            sourceRecipeId = getArguments().getString("recipeId", null);
        }

        if (MODE_EDIT.equals(mode)) {
            binding.tvFormHeader.setText("Izmena recepta");
            binding.btnSaveRecipe.setText("Sačuvaj izmene");
        } else if (MODE_FORK.equals(mode)) {
            binding.tvFormHeader.setText("Modifikacija recepta (nova verzija)");
            binding.tilModificationExplanation.setVisibility(View.VISIBLE);
            binding.btnSaveRecipe.setText("Objavi modifikovani recept");
        }

        binding.btnPickMainPhoto.setOnClickListener(v -> {
            pendingImageTarget = 0;
            pickImageLauncher.launch("image/*");
        });
        binding.btnAddExtraPhoto.setOnClickListener(v -> {
            pendingImageTarget = 1;
            pickImageLauncher.launch("image/*");
        });
        binding.btnPickVideo.setOnClickListener(v -> pickVideoLauncher.launch("video/*"));

        binding.btnAddIngredient.setOnClickListener(v -> openAddIngredientDialog());
        binding.btnAddStep.setOnClickListener(v -> openStepDialog(null, -1));
        binding.btnSaveRecipe.setOnClickListener(v -> validateAndSave());

        loadCatalogsAndSource();
    }

    private void loadCatalogsAndSource() {
        catalogRepository.getMealTypes(new ResultCallback<List<LookupItem>>() {
            @Override
            public void onSuccess(List<LookupItem> data) {
                if (!isAdded() || binding == null) return;
                mealTypes = data;
                ArrayAdapter<LookupItem> adapter = new ArrayAdapter<>(
                        requireContext(), android.R.layout.simple_dropdown_item_1line, mealTypes);
                binding.actvMealType.setAdapter(adapter);
                binding.actvMealType.setOnItemClickListener((p, v, pos, id) -> selectedMealType = mealTypes.get(pos));
                syncDropdownSelections();
            }

            @Override
            public void onError(String message) {}
        });

        catalogRepository.getDishTypes(new ResultCallback<List<LookupItem>>() {
            @Override
            public void onSuccess(List<LookupItem> data) {
                if (!isAdded() || binding == null) return;
                dishTypes = data;
                ArrayAdapter<LookupItem> adapter = new ArrayAdapter<>(
                        requireContext(), android.R.layout.simple_dropdown_item_1line, dishTypes);
                binding.actvDishType.setAdapter(adapter);
                binding.actvDishType.setOnItemClickListener((p, v, pos, id) -> selectedDishType = dishTypes.get(pos));
                syncDropdownSelections();
            }

            @Override
            public void onError(String message) {}
        });

        catalogRepository.getDietTypes(new ResultCallback<List<LookupItem>>() {
            @Override
            public void onSuccess(List<LookupItem> data) {
                if (!isAdded() || binding == null) return;
                dietTypes = data;
                ArrayAdapter<LookupItem> adapter = new ArrayAdapter<>(
                        requireContext(), android.R.layout.simple_dropdown_item_1line, dietTypes);
                binding.actvDietType.setAdapter(adapter);
                binding.actvDietType.setOnItemClickListener((p, v, pos, id) -> selectedDietType = dietTypes.get(pos));
                syncDropdownSelections();
            }

            @Override
            public void onError(String message) {}
        });

        catalogRepository.getIngredients(requireContext(), new ResultCallback<List<Ingredient>>() {
            @Override
            public void onSuccess(List<Ingredient> data) {
                if (!isAdded()) return;
                requireActivity().runOnUiThread(() -> catalogIngredients = data);
            }

            @Override
            public void onError(String message) {}
        });

        if (!MODE_CREATE.equals(mode) && !TextUtils.isEmpty(sourceRecipeId)) {
            binding.progressBar.setVisibility(View.VISIBLE);
            recipeRepository.getRecipeById(sourceRecipeId, new ResultCallback<Recipe>() {
                @Override
                public void onSuccess(Recipe data) {
                    if (!isAdded() || binding == null) return;
                    binding.progressBar.setVisibility(View.GONE);
                    loadedSourceRecipe = data;
                    prefillFromRecipe(data);
                }

                @Override
                public void onError(String message) {
                    if (!isAdded() || binding == null) return;
                    binding.progressBar.setVisibility(View.GONE);
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void prefillFromRecipe(Recipe r) {
        binding.etTitle.setText(MODE_FORK.equals(mode) ? (r.getTitle() + " (moja verzija)") : r.getTitle());
        binding.etServings.setText(String.valueOf(Math.max(1, r.getServings())));
        binding.etPrepTime.setText(String.valueOf(r.getTotalPrepTimeMinutes()));
        binding.etVideoUrl.setText(r.getVideoUrl() != null ? r.getVideoUrl() : "");
        binding.etOriginCountry.setText(r.getOriginCountry() != null ? r.getOriginCountry() : "");
        binding.etOriginRegion.setText(r.getOriginRegion() != null ? r.getOriginRegion() : "");
        binding.etOriginCity.setText(r.getOriginCity() != null ? r.getOriginCity() : "");
        binding.etStory.setText(r.getStory() != null ? r.getStory() : "");

        mainPhotoDataUri = r.getMainImageUrl();
        ImageUtils.loadImage(binding.ivMainPhotoPreview, mainPhotoDataUri, R.drawable.ic_recipe_placeholder);

        extraPhotoDataUris.clear();
        extraPhotoDataUris.addAll(r.getAdditionalImageUrls());
        updateExtraPhotoLabel();

        recipeIngredients.clear();
        for (RecipeIngredient ing : r.getIngredients()) {
            recipeIngredients.add(new RecipeIngredient(
                    ing.getIngredientId(), ing.getName(), ing.getType(), ing.getBrand(),
                    ing.getQuantity(), ing.getUnit(), ing.getQuantityNote(),
                    new ArrayList<>(ing.getAllergenIds())
            ));
        }
        renderIngredientsList();

        steps.clear();
        for (PreparationStep s : r.getSteps()) {
            PreparationStep copy = new PreparationStep(
                    s.getOrder(), s.getTitle(), s.getDescription(), s.getPrepType(), s.getDurationMinutes()
            );
            copy.setImageUrls(new ArrayList<>(s.getImageUrls()));
            steps.add(copy);
        }
        renderStepsList();
        syncDropdownSelections();
    }

    private void syncDropdownSelections() {
        if (loadedSourceRecipe == null || binding == null) return;
        for (LookupItem item : mealTypes) {
            if (item.getId().equals(loadedSourceRecipe.getMealTypeId())) {
                selectedMealType = item;
                binding.actvMealType.setText(item.getName(), false);
                break;
            }
        }
        for (LookupItem item : dishTypes) {
            if (item.getId().equals(loadedSourceRecipe.getDishTypeId())) {
                selectedDishType = item;
                binding.actvDishType.setText(item.getName(), false);
                break;
            }
        }
        for (LookupItem item : dietTypes) {
            if (item.getId().equals(loadedSourceRecipe.getDietTypeId())) {
                selectedDietType = item;
                binding.actvDietType.setText(item.getName(), false);
                break;
            }
        }
    }

    private void onImagePicked(@Nullable Uri uri) {
        if (uri == null || !isAdded()) return;
        AppDatabase.IO_EXECUTOR.execute(() -> {
            String dataUri = ImageUtils.uriToBase64DataUri(requireContext(), uri);
            if (!isAdded()) return;
            requireActivity().runOnUiThread(() -> {
                if (binding == null) return;
                if (dataUri == null) {
                    Toast.makeText(requireContext(), "Nije moguće obraditi sliku.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (pendingImageTarget == 0) {
                    mainPhotoDataUri = dataUri;
                    ImageUtils.loadImage(binding.ivMainPhotoPreview, dataUri, R.drawable.ic_recipe_placeholder);
                } else if (pendingImageTarget == 1) {
                    extraPhotoDataUris.add(dataUri);
                    updateExtraPhotoLabel();
                } else if (pendingImageTarget == 2 && pendingStepPhotoList != null) {
                    pendingStepPhotoList.add(dataUri);
                    if (pendingStepPhotoCounterView != null) {
                        pendingStepPhotoCounterView.setText("Dodato slika: " + pendingStepPhotoList.size());
                    }
                }
            });
        });
    }

    private void onVideoPicked(@Nullable Uri uri) {
        if (uri == null || binding == null) return;
        try {
            requireContext().getContentResolver().takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
        }
        binding.etVideoUrl.setText(uri.toString());
    }

    private void updateExtraPhotoLabel() {
        if (extraPhotoDataUris.isEmpty()) {
            binding.tvExtraPhotosCount.setVisibility(View.GONE);
        } else {
            binding.tvExtraPhotosCount.setVisibility(View.VISIBLE);
            binding.tvExtraPhotosCount.setText("Dodatnih fotografija: " + extraPhotoDataUris.size());
        }
    }

    private void openAddIngredientDialog() {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_add_recipe_ingredient, null);

        TextInputEditText etSearch = dialogView.findViewById(R.id.etSearchIngredient);
        ListView lvCatalog = dialogView.findViewById(R.id.lvCatalogIngredients);
        TextView tvSelected = dialogView.findViewById(R.id.tvSelectedIngredient);
        TextInputEditText etQuantity = dialogView.findViewById(R.id.etQuantity);
        TextInputEditText etUnit = dialogView.findViewById(R.id.etUnit);
        TextInputEditText etNote = dialogView.findViewById(R.id.etQuantityNote);

        List<Ingredient> filtered = new ArrayList<>(catalogIngredients);
        final Ingredient[] picked = new Ingredient[1];

        ArrayAdapter<Ingredient> listAdapter = new ArrayAdapter<Ingredient>(
                requireContext(), android.R.layout.simple_list_item_1, filtered) {
            @NonNull
            @Override
            public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                TextView tv = (TextView) super.getView(position, convertView, parent);
                Ingredient item = getItem(position);
                if (item != null) {
                    String label = item.getName() + " (" + item.getCategoryName() + ")";
                    if (item.isBranded() && !TextUtils.isEmpty(item.getBrand())) {
                        label += " [" + item.getBrand() + "]";
                        tv.setTextColor(ContextCompat.getColor(getContext(), R.color.branded_ingredient_text));
                        tv.setTypeface(null, Typeface.BOLD);
                    } else {
                        tv.setTextColor(ContextCompat.getColor(getContext(), R.color.md_theme_onSurface));
                        tv.setTypeface(null, Typeface.NORMAL);
                    }
                    tv.setText(label);
                }
                return tv;
            }
        };
        lvCatalog.setAdapter(listAdapter);

        lvCatalog.setOnItemClickListener((parent, v, position, id) -> {
            Ingredient ing = filtered.get(position);
            picked[0] = ing;
            tvSelected.setText("Izabrano: " + ing.getName()
                    + (ing.isAllowOptionalQuantity() ? " (količina opciona)" : ""));
            etUnit.setText(ing.getDefaultUnit());
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s != null ? s.toString().trim().toLowerCase() : "";
                filtered.clear();
                for (Ingredient ing : catalogIngredients) {
                    if (ing.getNameLower().contains(q)
                            || (ing.getBrand() != null && ing.getBrand().toLowerCase().contains(q))) {
                        filtered.add(ing);
                    }
                }
                listAdapter.notifyDataSetChanged();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Dodaj namirnicu u recept")
                .setView(dialogView)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Dodaj", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button btnPositive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            btnPositive.setOnClickListener(v -> {
                Ingredient ing = picked[0];
                if (ing == null) {
                    Toast.makeText(requireContext(), "Izaberite namirnicu sa liste.", Toast.LENGTH_SHORT).show();
                    return;
                }
                String qtyStr = etQuantity.getText() != null ? etQuantity.getText().toString().trim() : "";
                String unit = etUnit.getText() != null ? etUnit.getText().toString().trim() : ing.getDefaultUnit();
                String note = etNote.getText() != null ? etNote.getText().toString().trim() : "";

                Double qty = null;
                if (!TextUtils.isEmpty(qtyStr)) {
                    try {
                        qty = Double.parseDouble(qtyStr);
                        if (qty <= 0) {
                            Toast.makeText(requireContext(), "Količina mora biti veća od 0.", Toast.LENGTH_SHORT).show();
                            return;
                        }
                    } catch (NumberFormatException e) {
                        Toast.makeText(requireContext(), "Unesite ispravan broj za količinu.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                } else if (!ing.isAllowOptionalQuantity()) {
                    Toast.makeText(requireContext(), "Unesite količinu za ovu namirnicu.", Toast.LENGTH_SHORT).show();
                    return;
                }

                RecipeIngredient ri = new RecipeIngredient(
                        ing.getId(), ing.getName(), ing.getType(), ing.getBrand(),
                        qty, unit, note, new ArrayList<>(ing.getAllergenIds())
                );
                recipeIngredients.add(ri);
                renderIngredientsList();
                dialog.dismiss();
            });
        });

        dialog.show();
    }

    private void renderIngredientsList() {
        binding.containerFormIngredients.removeAllViews();
        int brandedColor = ContextCompat.getColor(requireContext(), R.color.branded_ingredient_text);
        int normalColor = ContextCompat.getColor(requireContext(), R.color.md_theme_onSurface);

        for (int i = 0; i < recipeIngredients.size(); i++) {
            final int idx = i;
            RecipeIngredient ing = recipeIngredients.get(i);

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, 6, 0, 6);

            TextView tv = new TextView(requireContext());
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tv.setText("• " + RecipeScalingCalculator.formatIngredientDisplay(ing, 1, 1));
            tv.setTextSize(15f);
            if (ing.isBranded()) {
                tv.setTextColor(brandedColor);
                tv.setTypeface(null, Typeface.BOLD);
            } else {
                tv.setTextColor(normalColor);
            }

            Button btnRemove = new com.google.android.material.button.MaterialButton(
                    requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            btnRemove.setText("×");
            btnRemove.setMinimumWidth(0);
            btnRemove.setMinWidth(0);
            btnRemove.setOnClickListener(v -> {
                recipeIngredients.remove(idx);
                renderIngredientsList();
            });

            row.addView(tv);
            row.addView(btnRemove);
            binding.containerFormIngredients.addView(row);
        }

        // Automatski alergeni
        List<String> allergens = AllergenResolver.resolveFromIngredients(recipeIngredients);
        if (allergens.isEmpty()) {
            binding.tvAutoAllergens.setText("Automatski prepoznati alergeni: nema");
        } else {
            List<String> names = new ArrayList<>();
            for (String id : allergens) {
                names.add(allergenNameMap.containsKey(id) ? allergenNameMap.get(id) : id);
            }
            binding.tvAutoAllergens.setText("Automatski prepoznati alergeni: " + TextUtils.join(", ", names));
        }
    }

    private void openStepDialog(@Nullable PreparationStep existing, int editIndex) {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_add_step, null);

        TextInputEditText etTitle = dialogView.findViewById(R.id.etStepTitle);
        TextInputEditText etDesc = dialogView.findViewById(R.id.etStepDescription);
        AutoCompleteTextView actvPrep = dialogView.findViewById(R.id.actvStepPrepType);
        TextInputLayout tilDuration = dialogView.findViewById(R.id.tilStepDuration);
        TextInputEditText etDuration = dialogView.findViewById(R.id.etStepDuration);
        Button btnAddPhoto = dialogView.findViewById(R.id.btnAddStepPhoto);
        TextView tvPhotosInfo = dialogView.findViewById(R.id.tvStepPhotosInfo);

        List<String> stepPhotos = existing != null
                ? new ArrayList<>(existing.getImageUrls()) : new ArrayList<>();
        tvPhotosInfo.setText("Dodato slika: " + stepPhotos.size());

        ArrayAdapter<String> prepAdapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_dropdown_item_1line, PreparationStep.ALL_PREP_TYPES);
        actvPrep.setAdapter(prepAdapter);

        Runnable updateDurationHint = () -> {
            String selectedPrep = actvPrep.getText().toString();
            boolean required = PreparationStep.isDurationMandatory(selectedPrep);
            tilDuration.setHint(required ? "Trajanje u minutima *" : "Trajanje u minutima (opciono)");
        };

        actvPrep.setOnItemClickListener((p, v, pos, id) -> updateDurationHint.run());

        if (existing != null) {
            etTitle.setText(existing.getTitle());
            etDesc.setText(existing.getDescription());
            actvPrep.setText(existing.getPrepType(), false);
            if (existing.getDurationMinutes() != null) {
                etDuration.setText(String.valueOf(existing.getDurationMinutes()));
            }
        } else {
            actvPrep.setText(PreparationStep.PREP_NO_HEAT, false);
        }
        updateDurationHint.run();

        btnAddPhoto.setOnClickListener(v -> {
            pendingImageTarget = 2;
            pendingStepPhotoList = stepPhotos;
            pendingStepPhotoCounterView = tvPhotosInfo;
            pickImageLauncher.launch("image/*");
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? "Dodaj korak pripreme" : "Izmeni korak")
                .setView(dialogView)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Sačuvaj korak", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button btnOk = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            btnOk.setOnClickListener(v -> {
                String title = etTitle.getText() != null ? etTitle.getText().toString().trim() : "";
                String desc = etDesc.getText() != null ? etDesc.getText().toString().trim() : "";
                String prep = actvPrep.getText() != null ? actvPrep.getText().toString().trim() : "";
                String durStr = etDuration.getText() != null ? etDuration.getText().toString().trim() : "";

                if (TextUtils.isEmpty(title) || TextUtils.isEmpty(desc)) {
                    Toast.makeText(requireContext(), "Unesite naslov i objašnjenje koraka.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (TextUtils.isEmpty(prep)) {
                    Toast.makeText(requireContext(), "Izaberite tip pripreme.", Toast.LENGTH_SHORT).show();
                    return;
                }

                Integer duration = null;
                if (!TextUtils.isEmpty(durStr)) {
                    try {
                        duration = Integer.parseInt(durStr);
                        if (duration <= 0) {
                            Toast.makeText(requireContext(), "Trajanje mora biti pozitivan broj minuta.", Toast.LENGTH_SHORT).show();
                            return;
                        }
                    } catch (NumberFormatException e) {
                        Toast.makeText(requireContext(), "Neispravno trajanje.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                } else if (PreparationStep.isDurationMandatory(prep)) {
                    Toast.makeText(requireContext(),
                            "Trajanje je obavezno za tip pripreme \"" + prep + "\".",
                            Toast.LENGTH_LONG).show();
                    return;
                }

                PreparationStep step = new PreparationStep(
                        editIndex >= 0 ? editIndex + 1 : steps.size() + 1,
                        title, desc, prep, duration
                );
                step.setImageUrls(stepPhotos);
                if (editIndex >= 0) {
                    steps.set(editIndex, step);
                } else {
                    steps.add(step);
                }
                renderStepsList();
                recalculatePrepTimeIfEmpty();
                dialog.dismiss();
            });
        });

        dialog.show();
    }

    private void recalculatePrepTimeIfEmpty() {
        int sum = 0;
        for (PreparationStep s : steps) {
            if (s.getDurationMinutes() != null) sum += s.getDurationMinutes();
        }
        String current = binding.etPrepTime.getText() != null ? binding.etPrepTime.getText().toString().trim() : "";
        if (sum > 0 && TextUtils.isEmpty(current)) {
            binding.etPrepTime.setText(String.valueOf(sum));
        }
    }

    private void renderStepsList() {
        binding.containerFormSteps.removeAllViews();
        int pad = Math.round(10 * getResources().getDisplayMetrics().density);
        int margin = Math.round(8 * getResources().getDisplayMetrics().density);

        for (int i = 0; i < steps.size(); i++) {
            final int idx = i;
            PreparationStep s = steps.get(i);
            s.setOrder(i + 1);

            MaterialCardView card = new MaterialCardView(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = margin;
            card.setLayoutParams(lp);
            card.setStrokeWidth(1);
            card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.md_theme_outline));

            LinearLayout box = new LinearLayout(requireContext());
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(pad, pad, pad, pad);

            TextView tvTitle = new TextView(requireContext());
            tvTitle.setText("Korak " + (i + 1) + ": " + s.getTitle());
            tvTitle.setTypeface(null, Typeface.BOLD);
            box.addView(tvTitle);

            String meta = s.getPrepType()
                    + (s.getDurationMinutes() != null ? " • " + s.getDurationMinutes() + " min" : "")
                    + (!s.getImageUrls().isEmpty() ? " • Slike: " + s.getImageUrls().size() : "");
            TextView tvMeta = new TextView(requireContext());
            tvMeta.setText(meta);
            tvMeta.setTextSize(12f);
            tvMeta.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_primary));
            box.addView(tvMeta);

            TextView tvDesc = new TextView(requireContext());
            tvDesc.setText(s.getDescription());
            tvDesc.setPadding(0, 4, 0, 6);
            box.addView(tvDesc);

            LinearLayout actions = new LinearLayout(requireContext());
            actions.setOrientation(LinearLayout.HORIZONTAL);

            if (i > 0) {
                Button up = makeSmallTextButton("↑");
                up.setOnClickListener(v -> {
                    Collections.swap(steps, idx, idx - 1);
                    renderStepsList();
                });
                actions.addView(up);
            }
            if (i < steps.size() - 1) {
                Button down = makeSmallTextButton("↓");
                down.setOnClickListener(v -> {
                    Collections.swap(steps, idx, idx + 1);
                    renderStepsList();
                });
                actions.addView(down);
            }

            Button edit = makeSmallTextButton("Izmeni");
            edit.setOnClickListener(v -> openStepDialog(s, idx));
            actions.addView(edit);

            Button del = makeSmallTextButton("Obriši");
            del.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_error));
            del.setOnClickListener(v -> {
                steps.remove(idx);
                renderStepsList();
            });
            actions.addView(del);

            box.addView(actions);
            card.addView(box);
            binding.containerFormSteps.addView(card);
        }
    }

    private Button makeSmallTextButton(String label) {
        Button b = new com.google.android.material.button.MaterialButton(
                requireContext(), null, com.google.android.material.R.attr.borderlessButtonStyle);
        b.setText(label);
        b.setMinimumWidth(0);
        b.setMinWidth(0);
        return b;
    }

    private void validateAndSave() {
        User currentUser = sessionViewModel.getCurrentUser().getValue();
        if (currentUser == null) return;

        String title = getText(binding.etTitle);
        String servingsStr = getText(binding.etServings);
        String prepTimeStr = getText(binding.etPrepTime);

        if (TextUtils.isEmpty(title)) {
            Toast.makeText(requireContext(), "Unesite naziv recepta.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (selectedMealType == null || selectedDishType == null || selectedDietType == null) {
            Toast.makeText(requireContext(), "Izaberite tip obroka, tip jela i tip ishrane.", Toast.LENGTH_SHORT).show();
            return;
        }
        int servings;
        int totalPrep;
        try {
            servings = Integer.parseInt(servingsStr);
            totalPrep = Integer.parseInt(prepTimeStr);
            if (servings <= 0 || totalPrep <= 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            Toast.makeText(requireContext(), "Unesite ispravan broj porcija i ukupno vreme pripreme.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (recipeIngredients.isEmpty()) {
            Toast.makeText(requireContext(), "Dodajte bar jednu namirnicu.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (steps.isEmpty()) {
            Toast.makeText(requireContext(), "Dodajte bar jedan korak pripreme.", Toast.LENGTH_SHORT).show();
            return;
        }

        Recipe recipe = MODE_EDIT.equals(mode) && loadedSourceRecipe != null
                ? loadedSourceRecipe : new Recipe();

        recipe.setTitle(title);
        if (!MODE_EDIT.equals(mode)) {
            recipe.setAuthorId(currentUser.getUid());
            recipe.setAuthorUsername(currentUser.getUsername());
            // Snimak regiona autora u trenutku objave (naknadna promena na profilu ne menja ovaj recept)
            recipe.setAuthorRegion(currentUser.getRegion());
        }
        recipe.setMealTypeId(selectedMealType.getId());
        recipe.setMealTypeName(selectedMealType.getName());
        recipe.setDishTypeId(selectedDishType.getId());
        recipe.setDishTypeName(selectedDishType.getName());
        recipe.setDietTypeId(selectedDietType.getId());
        recipe.setDietTypeName(selectedDietType.getName());
        recipe.setServings(servings);
        recipe.setTotalPrepTimeMinutes(totalPrep);
        recipe.setMainImageUrl(mainPhotoDataUri);
        recipe.setAdditionalImageUrls(new ArrayList<>(extraPhotoDataUris));
        recipe.setVideoUrl(getText(binding.etVideoUrl));
        recipe.setOriginCountry(getText(binding.etOriginCountry));
        recipe.setOriginRegion(getText(binding.etOriginRegion));
        recipe.setOriginCity(getText(binding.etOriginCity));
        recipe.setStory(getText(binding.etStory));
        recipe.setIngredients(new ArrayList<>(recipeIngredients));
        recipe.setSteps(new ArrayList<>(steps));

        if (MODE_FORK.equals(mode) && loadedSourceRecipe != null) {
            recipe.setId(null); // novi ID
            recipe.setOriginalRecipeId(loadedSourceRecipe.getId());
            recipe.setOriginalRecipeTitle(loadedSourceRecipe.getTitle());
            recipe.setModificationExplanation(getText(binding.etModificationExplanation));
            recipe.setAverageRating(0.0);
            recipe.setRatingCount(0);
        }

        // Specifikacija tačka 3: prilikom izmene zatražiti potvrdu!
        if (MODE_EDIT.equals(mode)) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Potvrda izmene recepta")
                    .setMessage("Da li ste sigurni da želite da sačuvate izmene na receptu \"" + title + "\"?")
                    .setNegativeButton(R.string.btn_cancel, null)
                    .setPositiveButton("Sačuvaj izmene", (d, w) -> persistRecipe(recipe))
                    .show();
        } else {
            persistRecipe(recipe);
        }
    }

    private void persistRecipe(Recipe recipe) {
        binding.progressBar.setVisibility(View.VISIBLE);
        binding.btnSaveRecipe.setEnabled(false);

        ResultCallback<Recipe> cb = new ResultCallback<Recipe>() {
            @Override
            public void onSuccess(Recipe saved) {
                if (!isAdded() || binding == null) return;
                binding.progressBar.setVisibility(View.GONE);
                binding.btnSaveRecipe.setEnabled(true);
                sessionViewModel.refreshSession();
                Toast.makeText(requireContext(), "Recept je uspešno sačuvan!", Toast.LENGTH_SHORT).show();
                Navigation.findNavController(binding.getRoot()).navigateUp();
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) return;
                binding.progressBar.setVisibility(View.GONE);
                binding.btnSaveRecipe.setEnabled(true);
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
            }
        };

        if (MODE_EDIT.equals(mode)) {
            recipeRepository.updateRecipe(recipe, cb);
        } else {
            recipeRepository.createRecipe(recipe, cb);
        }
    }

    private String getText(TextInputEditText et) {
        return et.getText() != null ? et.getText().toString().trim() : "";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
