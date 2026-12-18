package com.example.recipeapp.ui.search;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.recipeapp.databinding.FragmentSimplePlaceholderBinding;

/**
 * Biće u potpunosti implementirano u Fazi 3 (osnovna/napredna pretraga i pretraga po namirnicama).
 */
public class SearchFragment extends Fragment {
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
        binding.tvPlaceholderBadge.setText("Faza 3 — Student 2");
        binding.tvPlaceholderTitle.setText("Pretraga recepata");
        binding.tvPlaceholderDescription.setText("Osnovna i napredna pretraga + pretraga po dostupnim namirnicama dolaze u Fazi 3.");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
