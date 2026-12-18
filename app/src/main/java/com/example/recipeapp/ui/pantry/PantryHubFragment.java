package com.example.recipeapp.ui.pantry;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.recipeapp.databinding.FragmentSimplePlaceholderBinding;

/**
 * Biće u potpunosti implementirano u Fazi 4 (offline namirnice, bar-kod skener, liste za kupovinu i arhiva).
 */
public class PantryHubFragment extends Fragment {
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
        binding.tvPlaceholderBadge.setText("Faza 4 — Student 2");
        binding.tvPlaceholderTitle.setText("Namirnice i Liste za kupovinu");
        binding.tvPlaceholderDescription.setText("Evidencija namirnica (offline + bar-kod skener), liste za kupovinu i arhiva dolaze u Fazi 4.");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
