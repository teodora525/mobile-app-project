package com.example.recipeapp.ui.pantry;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ExperimentalGetImage;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.local.entity.PantryItemEntity;
import com.example.recipeapp.data.remote.api.OpenFoodFactsClient;
import com.example.recipeapp.data.repository.PantryRepository;
import com.example.recipeapp.data.repository.ShoppingListRepository;
import com.example.recipeapp.databinding.FragmentBarcodeScannerBinding;
import com.example.recipeapp.domain.model.Ingredient;
import com.example.recipeapp.domain.model.ShoppingList;
import com.example.recipeapp.domain.model.ShoppingListItem;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.ui.auth.SessionViewModel;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Skeniranje bar-koda (CameraX + ML Kit) i preuzimanje podataka sa Open Food Facts API-ja (tačka 10.1).
 * Podržava dodavanje u evidenciju namirnica (PANTRY) ili direktno na listu za kupovinu (SHOPPING).
 */
public class BarcodeScannerFragment extends Fragment {
    public static final String TARGET_PANTRY = "PANTRY";
    public static final String TARGET_SHOPPING = "SHOPPING";

    private FragmentBarcodeScannerBinding binding;
    private SessionViewModel sessionViewModel;
    private final PantryRepository pantryRepository = new PantryRepository();
    private final ShoppingListRepository shoppingListRepository = new ShoppingListRepository();

    private String targetMode = TARGET_PANTRY;
    @Nullable
    private String shoppingListId;
    @Nullable
    private Long selectedExpiryMillis = null;

    private ExecutorService cameraExecutor;
    private BarcodeScanner barcodeScanner;
    private volatile boolean scanPaused = false;
    private String currentBarcode = "";

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startCamera();
                } else if (binding != null) {
                    binding.tvCameraOverlay.setText("Dozvola za kameru nije odobrena — koristite ručni unos bar-koda ispod.");
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentBarcodeScannerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionViewModel = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);

        if (getArguments() != null) {
            targetMode = getArguments().getString("targetMode", TARGET_PANTRY);
            shoppingListId = getArguments().getString("shoppingListId", null);
        }

        if (TARGET_SHOPPING.equals(targetMode)) {
            binding.layoutExpiryRow.setVisibility(View.GONE);
            binding.btnSaveScanned.setText("Dodaj na listu za kupovinu");
        }

        cameraExecutor = Executors.newSingleThreadExecutor();
        barcodeScanner = BarcodeScanning.getClient();

        binding.btnLookupBarcode.setOnClickListener(v -> {
            String code = binding.etManualBarcode.getText() != null
                    ? binding.etManualBarcode.getText().toString().trim() : "";
            if (TextUtils.isEmpty(code)) {
                Toast.makeText(requireContext(), "Unesite bar-kod.", Toast.LENGTH_SHORT).show();
                return;
            }
            lookupBarcode(code);
        });

        binding.btnPickScannedExpiry.setOnClickListener(v -> pickExpiryDate());
        binding.btnRescan.setOnClickListener(v -> {
            scanPaused = false;
            binding.cardScannedProduct.setVisibility(View.GONE);
            binding.tvLookupStatus.setVisibility(View.GONE);
            binding.tvCameraOverlay.setText("Usmerite kameru ka bar-kodu proizvoda");
        });
        binding.btnSaveScanned.setOnClickListener(v -> saveScannedProduct());

        // Dinamički zahtev za dozvolu za kameru
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void startCamera() {
        if (!isAdded() || binding == null) return;
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(requireContext());
        future.addListener(() -> {
            try {
                if (!isAdded() || binding == null) return;
                ProcessCameraProvider cameraProvider = future.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(binding.previewView.getSurfaceProvider());

                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();
                analysis.setAnalyzer(cameraExecutor, this::analyzeImage);

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(getViewLifecycleOwner(),
                        CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis);
            } catch (Exception e) {
                if (isAdded() && binding != null) {
                    binding.tvCameraOverlay.setText("Kamera nije dostupna — koristite ručni unos bar-koda.");
                }
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    @OptIn(markerClass = ExperimentalGetImage.class)
    private void analyzeImage(@NonNull ImageProxy imageProxy) {
        if (scanPaused || imageProxy.getImage() == null) {
            imageProxy.close();
            return;
        }
        InputImage inputImage = InputImage.fromMediaImage(
                imageProxy.getImage(), imageProxy.getImageInfo().getRotationDegrees());

        barcodeScanner.process(inputImage)
                .addOnSuccessListener(barcodes -> {
                    if (!scanPaused && barcodes != null && !barcodes.isEmpty()) {
                        for (Barcode b : barcodes) {
                            String raw = b.getRawValue();
                            if (!TextUtils.isEmpty(raw)) {
                                scanPaused = true;
                                if (isAdded()) {
                                    requireActivity().runOnUiThread(() -> {
                                        if (binding != null) {
                                            binding.etManualBarcode.setText(raw);
                                            lookupBarcode(raw);
                                        }
                                    });
                                }
                                break;
                            }
                        }
                    }
                })
                .addOnCompleteListener(task -> imageProxy.close());
    }

    private void lookupBarcode(String barcode) {
        currentBarcode = barcode.trim();
        scanPaused = true;
        binding.progressLookup.setVisibility(View.VISIBLE);
        binding.tvLookupStatus.setVisibility(View.VISIBLE);
        binding.tvLookupStatus.setText("Pretražujem Open Food Facts za bar-kod " + currentBarcode + "...");
        binding.cardScannedProduct.setVisibility(View.GONE);

        OpenFoodFactsClient.lookupBarcode(requireContext(), currentBarcode,
                new ResultCallback<OpenFoodFactsClient.ScannedProduct>() {
                    @Override
                    public void onSuccess(OpenFoodFactsClient.ScannedProduct product) {
                        if (!isAdded()) return;
                        requireActivity().runOnUiThread(() -> {
                            if (binding == null) return;
                            binding.progressLookup.setVisibility(View.GONE);
                            binding.tvLookupStatus.setText(product.fromOpenFoodFacts
                                    ? "Pronađeno u Open Food Facts bazi (bar-kod: " + currentBarcode + ")"
                                    : "Pronađeno u lokalnom katalogu (bar-kod: " + currentBarcode + ")");
                            binding.etProductName.setText(product.name);
                            binding.etProductBrand.setText(product.brand);
                            binding.etPackageQty.setText(product.packageQuantity != null
                                    ? String.valueOf(product.packageQuantity) : "1");
                            binding.etProductUnit.setText(!TextUtils.isEmpty(product.unit) ? product.unit : "kom");
                            binding.etPieceCount.setText("1");
                            binding.cardScannedProduct.setVisibility(View.VISIBLE);
                        });
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded()) return;
                        requireActivity().runOnUiThread(() -> {
                            if (binding == null) return;
                            binding.progressLookup.setVisibility(View.GONE);
                            binding.tvLookupStatus.setText("Proizvod nije pronađen u Open Food Facts bazi (bar-kod: "
                                    + currentBarcode + "). Unesite podatke ručno:");
                            binding.etProductName.setText("");
                            binding.etProductBrand.setText("");
                            binding.etPackageQty.setText("1");
                            binding.etProductUnit.setText("kom");
                            binding.etPieceCount.setText("1");
                            binding.cardScannedProduct.setVisibility(View.VISIBLE);
                        });
                    }
                });
    }

    private void pickExpiryDate() {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, 14);
        new DatePickerDialog(requireContext(), (dp, year, month, dayOfMonth) -> {
            Calendar chosen = Calendar.getInstance();
            chosen.set(year, month, dayOfMonth, 9, 0, 0);
            selectedExpiryMillis = chosen.getTimeInMillis();
            SimpleDateFormat df = new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());
            binding.tvScannedExpiry.setText("Rok trajanja: " + df.format(new Date(selectedExpiryMillis)));
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void saveScannedProduct() {
        String name = binding.etProductName.getText() != null ? binding.etProductName.getText().toString().trim() : "";
        String brand = binding.etProductBrand.getText() != null ? binding.etProductBrand.getText().toString().trim() : "";
        String pkgStr = binding.etPackageQty.getText() != null ? binding.etPackageQty.getText().toString().trim() : "";
        String unit = binding.etProductUnit.getText() != null ? binding.etProductUnit.getText().toString().trim() : "kom";
        String countStr = binding.etPieceCount.getText() != null ? binding.etPieceCount.getText().toString().trim() : "1";

        if (TextUtils.isEmpty(name)) {
            Toast.makeText(requireContext(), "Unesite naziv proizvoda.", Toast.LENGTH_SHORT).show();
            return;
        }

        double pkgQty = 1.0;
        int pieces = 1;
        try {
            if (!TextUtils.isEmpty(pkgStr)) pkgQty = Double.parseDouble(pkgStr);
        } catch (NumberFormatException ignored) {
        }
        try {
            if (!TextUtils.isEmpty(countStr)) pieces = Math.max(1, Integer.parseInt(countStr));
        } catch (NumberFormatException ignored) {
        }
        double totalQty = pkgQty * pieces;
        String itemType = TextUtils.isEmpty(brand) ? Ingredient.TYPE_GENERIC : Ingredient.TYPE_BRANDED;

        User currentUser = sessionViewModel.getCurrentUser().getValue();
        String uid = currentUser != null ? currentUser.getUid() : "local_guest";

        if (TARGET_SHOPPING.equals(targetMode) && !TextUtils.isEmpty(shoppingListId) && currentUser != null) {
            shoppingListRepository.getListById(currentUser.getUid(), shoppingListId,
                    new ResultCallback<ShoppingList>() {
                        @Override
                        public void onSuccess(ShoppingList list) {
                            ShoppingListItem item = new ShoppingListItem();
                            item.setItemId(UUID.randomUUID().toString());
                            item.setIngredientName(name);
                            item.setIngredientType(itemType);
                            item.setBrand(brand);
                            item.setBarcode(currentBarcode);
                            item.setQuantity(totalQty);
                            item.setUnit(unit);
                            item.setPurchased(false);

                            ShoppingListRepository.mergeItemsIntoList(list, Collections.singletonList(item));
                            shoppingListRepository.saveList(requireContext(), list,
                                    new ResultCallback<ShoppingListRepository.SaveResult>() {
                                        @Override
                                        public void onSuccess(ShoppingListRepository.SaveResult data) {
                                            if (!isAdded() || binding == null) return;
                                            Toast.makeText(requireContext(),
                                                    "Dodato na listu za kupovinu: " + name,
                                                    Toast.LENGTH_SHORT).show();
                                            Navigation.findNavController(binding.getRoot()).navigateUp();
                                        }

                                        @Override
                                        public void onError(String message) {
                                            if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                                        }
                                    });
                        }

                        @Override
                        public void onError(String message) {
                            if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                        }
                    });
            return;
        }

        // Dodavanje u evidenciju namirnica (PANTRY) — uvećava količinu ako isti bar-kod već postoji!
        PantryItemEntity entity = new PantryItemEntity();
        entity.id = UUID.randomUUID().toString();
        entity.userId = uid;
        entity.ingredientName = name;
        entity.ingredientType = itemType;
        entity.brand = TextUtils.isEmpty(brand) ? null : brand;
        entity.barcode = TextUtils.isEmpty(currentBarcode) ? null : currentBarcode;
        entity.quantity = totalQty;
        entity.unit = unit;
        entity.expiryDateMillis = selectedExpiryMillis;

        pantryRepository.saveItem(requireContext(), entity, true, new ResultCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean mergedByBarcode) {
                if (!isAdded()) return;
                requireActivity().runOnUiThread(() -> {
                    if (binding == null) return;
                    Toast.makeText(requireContext(),
                            Boolean.TRUE.equals(mergedByBarcode)
                                    ? "Proizvod već postoji — količina je uvećana!"
                                    : "Namirnica je sačuvana u evidenciji.",
                            Toast.LENGTH_LONG).show();
                    Navigation.findNavController(binding.getRoot()).navigateUp();
                });
            }

            @Override
            public void onError(String message) {}
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (cameraExecutor != null) cameraExecutor.shutdown();
        if (barcodeScanner != null) barcodeScanner.close();
        binding = null;
    }
}
