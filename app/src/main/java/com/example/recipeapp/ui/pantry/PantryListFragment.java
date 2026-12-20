package com.example.recipeapp.ui.pantry;

import android.app.DatePickerDialog;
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
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.recipeapp.R;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.local.entity.PantryItemEntity;
import com.example.recipeapp.data.repository.CatalogRepository;
import com.example.recipeapp.data.repository.PantryRepository;
import com.example.recipeapp.databinding.FragmentPantryListBinding;
import com.example.recipeapp.databinding.ItemPantryBinding;
import com.example.recipeapp.domain.model.Ingredient;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.domain.usecase.RecipeScalingCalculator;
import com.example.recipeapp.ui.auth.SessionViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Offline-first evidencija korisnikovih namirnica (tačke 10 i 10.1).
 */
public class PantryListFragment extends Fragment {
    private FragmentPantryListBinding binding;
    private SessionViewModel sessionViewModel;
    private final PantryRepository pantryRepository = new PantryRepository();
    private final CatalogRepository catalogRepository = new CatalogRepository();

    private PantryAdapter adapter;
    private List<Ingredient> catalogIngredients = new ArrayList<>();
    private String activeUid = "local_guest";
    @Nullable
    private LiveData<List<PantryItemEntity>> activeLiveData;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPantryListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionViewModel = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);

        binding.rvPantryItems.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new PantryAdapter(
                item -> openAddEditDialog(item),
                this::confirmDelete
        );
        binding.rvPantryItems.setAdapter(adapter);

        binding.btnAddPantryItem.setOnClickListener(v -> openAddEditDialog(null));
        binding.btnScanBarcodePantry.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString("targetMode", BarcodeScannerFragment.TARGET_PANTRY);
            Navigation.findNavController(requireActivity(), R.id.nav_host_fragment)
                    .navigate(R.id.barcodeScannerFragment, args);
        });
        binding.btnSyncNow.setOnClickListener(v -> {
            pantryRepository.triggerSync(requireContext(), activeUid);
            Toast.makeText(requireContext(), "Sinhronizacija pokrenuta (čim postoji internet veza).", Toast.LENGTH_SHORT).show();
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

        sessionViewModel.getCurrentUser().observe(getViewLifecycleOwner(), user -> {
            activeUid = user != null ? user.getUid() : "local_guest";
            observePantryForUser(activeUid);
            if (user != null) {
                pantryRepository.triggerSync(requireContext(), activeUid);
            }
        });
    }

    private void observePantryForUser(String uid) {
        if (activeLiveData != null) {
            activeLiveData.removeObservers(getViewLifecycleOwner());
        }
        activeLiveData = pantryRepository.observeItems(requireContext(), uid);
        activeLiveData.observe(getViewLifecycleOwner(), items -> {
            if (binding == null) return;
            List<PantryItemEntity> list = items != null ? items : new ArrayList<>();
            adapter.submitList(list);
            binding.tvPantryEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);

            int pendingCount = 0;
            for (PantryItemEntity e : list) {
                if (!PantryItemEntity.SYNC_SYNCED.equals(e.syncStatus)) {
                    pendingCount++;
                }
            }
            if ("local_guest".equals(uid)) {
                binding.tvSyncStatus.setText("Lokalni režim gosta (prijavite se za sinhronizaciju u oblaku)");
            } else if (pendingCount > 0) {
                binding.tvSyncStatus.setText("Offline-first: čeka sinhronizaciju (" + pendingCount + " stavki)");
            } else {
                binding.tvSyncStatus.setText("Sinhronizovano sa bazom (" + list.size() + " namirnica)");
            }
        });
    }

    private void openAddEditDialog(@Nullable PantryItemEntity existing) {
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_pantry_item, null);

        TextInputEditText etSearch = view.findViewById(R.id.etPantrySearchCatalog);
        ListView lvCatalog = view.findViewById(R.id.lvPantryCatalog);
        TextView tvPicked = view.findViewById(R.id.tvPickedCatalogName);
        TextInputEditText etBrand = view.findViewById(R.id.etPantryBrand);
        TextInputEditText etQty = view.findViewById(R.id.etPantryQty);
        TextInputEditText etUnit = view.findViewById(R.id.etPantryUnit);
        TextView tvExpiry = view.findViewById(R.id.tvPantryExpiryPicked);
        Button btnPickExpiry = view.findViewById(R.id.btnPickPantryExpiry);

        final Ingredient[] selectedIng = new Ingredient[1];
        final Long[] expiryMillis = {existing != null ? existing.expiryDateMillis : null};
        SimpleDateFormat df = new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());

        if (existing != null) {
            tvPicked.setText("Namirnica: " + existing.ingredientName);
            etBrand.setText(existing.brand != null ? existing.brand : "");
            if (existing.quantity != null) etQty.setText(RecipeScalingCalculator.formatQuantity(existing.quantity));
            etUnit.setText(existing.unit != null ? existing.unit : "");
            if (existing.expiryDateMillis != null) {
                tvExpiry.setText("Rok trajanja: " + df.format(new Date(existing.expiryDateMillis)));
            }
            // Kod izmene sakrivamo pretragu kataloga ako već postoji naziv
            view.findViewById(R.id.tilSearchCatalog).setVisibility(View.GONE);
            lvCatalog.setVisibility(View.GONE);
        } else {
            List<Ingredient> filtered = new ArrayList<>(catalogIngredients);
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
                Ingredient chosen = filtered.get(pos);
                selectedIng[0] = chosen;
                tvPicked.setText("Izabrano: " + chosen.getName());
                if (chosen.getBrand() != null) etBrand.setText(chosen.getBrand());
                etUnit.setText(chosen.getDefaultUnit());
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
                    catAdapter.notifyDataSetChanged();
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        }

        btnPickExpiry.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            if (expiryMillis[0] != null) cal.setTimeInMillis(expiryMillis[0]);
            else cal.add(Calendar.DAY_OF_MONTH, 10);
            new DatePickerDialog(requireContext(), (dp, y, m, d) -> {
                Calendar chosen = Calendar.getInstance();
                chosen.set(y, m, d, 9, 0, 0);
                expiryMillis[0] = chosen.getTimeInMillis();
                tvExpiry.setText("Rok trajanja: " + df.format(new Date(expiryMillis[0])));
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? "Dodaj namirnicu u evidenciju" : "Izmeni namirnicu")
                .setView(view)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_save, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button btnSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            btnSave.setOnClickListener(v -> {
                if (existing == null && selectedIng[0] == null) {
                    Toast.makeText(requireContext(), "Izaberite namirnicu iz predefinisane liste.", Toast.LENGTH_SHORT).show();
                    return;
                }

                PantryItemEntity entity = existing != null ? existing : new PantryItemEntity();
                if (existing == null) {
                    entity.id = UUID.randomUUID().toString();
                    entity.userId = activeUid;
                    entity.ingredientId = selectedIng[0].getId();
                    entity.ingredientName = selectedIng[0].getName();
                    entity.ingredientType = selectedIng[0].getType();
                    entity.barcode = selectedIng[0].getBarcode();
                }

                String brand = etBrand.getText() != null ? etBrand.getText().toString().trim() : "";
                entity.brand = TextUtils.isEmpty(brand) ? null : brand;
                if (!TextUtils.isEmpty(brand)) {
                    entity.ingredientType = Ingredient.TYPE_BRANDED;
                }

                String qtyStr = etQty.getText() != null ? etQty.getText().toString().trim() : "";
                if (!TextUtils.isEmpty(qtyStr)) {
                    try {
                        entity.quantity = Double.parseDouble(qtyStr);
                    } catch (NumberFormatException e) {
                        Toast.makeText(requireContext(), "Unesite ispravan broj za količinu.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                } else {
                    entity.quantity = null;
                }

                String unit = etUnit.getText() != null ? etUnit.getText().toString().trim() : "";
                entity.unit = TextUtils.isEmpty(unit) ? null : unit;
                entity.expiryDateMillis = expiryMillis[0];

                pantryRepository.saveItem(requireContext(), entity, existing == null, new ResultCallback<Boolean>() {
                    @Override
                    public void onSuccess(Boolean mergedByBarcode) {
                        if (!isAdded()) return;
                        requireActivity().runOnUiThread(() -> {
                            dialog.dismiss();
                            String msg = Boolean.TRUE.equals(mergedByBarcode)
                                    ? "Isti bar-kod već postoji — količina je uvećana!"
                                    : (entity.expiryDateMillis != null
                                    ? "Sačuvano lokalno! Podsetnik za istek roka je zakazan."
                                    : "Sačuvano u lokalnoj evidenciji.");
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                        });
                    }

                    @Override
                    public void onError(String message) {}
                });
            });
        });

        dialog.show();
    }

    private void confirmDelete(PantryItemEntity item) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Ukloni namirnicu")
                .setMessage("Ukloniti \"" + item.ingredientName + "\" iz evidencije?")
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Ukloni", (d, w) -> pantryRepository.deleteItem(requireContext(), item))
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private interface OnPantryAction {
        void onAction(PantryItemEntity item);
    }

    private static class PantryAdapter extends RecyclerView.Adapter<PantryAdapter.VH> {
        private final List<PantryItemEntity> items = new ArrayList<>();
        private final OnPantryAction onEdit;
        private final OnPantryAction onDelete;
        private final SimpleDateFormat df = new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());

        PantryAdapter(OnPantryAction onEdit, OnPantryAction onDelete) {
            this.onEdit = onEdit;
            this.onDelete = onDelete;
        }

        void submitList(List<PantryItemEntity> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemPantryBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            PantryItemEntity item = items.get(position);
            ItemPantryBinding b = holder.binding;

            String title = item.ingredientName;
            if (!TextUtils.isEmpty(item.brand)) title += " [" + item.brand + "]";
            b.tvPantryName.setText(title);

            boolean isBranded = Ingredient.TYPE_BRANDED.equalsIgnoreCase(item.ingredientType)
                    || !TextUtils.isEmpty(item.brand);
            b.tvPantryName.setTextColor(ContextCompat.getColor(
                    b.getRoot().getContext(),
                    isBranded ? R.color.branded_ingredient_text : R.color.md_theme_onSurface
            ));

            List<String> details = new ArrayList<>();
            if (item.quantity != null) {
                details.add("Količina: " + RecipeScalingCalculator.formatQuantity(item.quantity)
                        + (!TextUtils.isEmpty(item.unit) ? " " + item.unit : ""));
            }
            if (!TextUtils.isEmpty(item.barcode)) {
                details.add("Bar-kod: " + item.barcode);
            }
            b.tvPantryDetails.setText(details.isEmpty() ? "Bez dodatnih detalja" : TextUtils.join(" • ", details));

            if (item.expiryDateMillis != null && item.expiryDateMillis > 0L) {
                b.tvPantryExpiry.setVisibility(View.VISIBLE);
                long diffDays = (item.expiryDateMillis - System.currentTimeMillis()) / (24L * 60L * 60L * 1000L);
                String dateStr = df.format(new Date(item.expiryDateMillis));
                if (diffDays < 0) {
                    b.tvPantryExpiry.setText("Rok istekao: " + dateStr);
                    b.tvPantryExpiry.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.md_theme_error));
                } else if (diffDays <= 7) {
                    b.tvPantryExpiry.setText("Uskoro ističe (" + diffDays + " dana): " + dateStr);
                    b.tvPantryExpiry.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.status_warning_text));
                } else {
                    b.tvPantryExpiry.setText("Rok trajanja: " + dateStr);
                    b.tvPantryExpiry.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.md_theme_onSurfaceVariant));
                }
            } else {
                b.tvPantryExpiry.setVisibility(View.GONE);
            }

            if (PantryItemEntity.SYNC_SYNCED.equals(item.syncStatus)) {
                b.tvPantrySyncBadge.setText("✓ Sinhronizovano");
                b.tvPantrySyncBadge.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.status_ready_text));
            } else {
                b.tvPantrySyncBadge.setText("⏳ Lokalno (čeka sinhronizaciju)");
                b.tvPantrySyncBadge.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.status_warning_text));
            }

            b.btnEditPantry.setOnClickListener(v -> onEdit.onAction(item));
            b.btnDeletePantry.setOnClickListener(v -> onDelete.onAction(item));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final ItemPantryBinding binding;

            VH(ItemPantryBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }
}
