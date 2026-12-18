package com.example.recipeapp.ui.placeholder;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.recipeapp.databinding.FragmentSimplePlaceholderBinding;

public class AdminCatalogPlaceholderFragment extends Fragment {
    private FragmentSimplePlaceholderBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSimplePlaceholderBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.tvPlaceholderTitle.setText("Kategorije, tipovi i alergeni");
        binding.tvPlaceholderDescription.setText(
                "Administriranje tipova recepata, kategorija namirnica, alergena i korisničkih zahteva (tačke 3.2 i 3.3) " +
                "pripada Studentu 3. Baza je već popunjena seed podacima."
        );
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
