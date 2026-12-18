package com.example.recipeapp.ui.placeholder;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.recipeapp.databinding.FragmentSimplePlaceholderBinding;

public class MapPlaceholderFragment extends Fragment {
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
        binding.tvPlaceholderTitle.setText("Mapa recepata");
        binding.tvPlaceholderDescription.setText(
                "Interaktivna mapa sa klasterovanjem i filtriranjem (tačke 12 i 13) pripada Studentu 3. " +
                "Polja za poreklo recepta (država, region, grad) i region autora su već uključena u zajednički model."
        );
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
