package com.example.recipeapp.ui.report;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.recipeapp.databinding.FragmentSimplePlaceholderBinding;

/**
 * Biće zamenjeno punom implementacijom upravljanja prijavama u Fazi 3 (tačka 9.1).
 */
public class AdminReportsStubFragment extends Fragment {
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
        binding.tvPlaceholderTitle.setText("Upravljanje prijavama");
        binding.tvPlaceholderDescription.setText("Pregled aktivnih i obrađenih prijava sadržaja, uklanjanje sadržaja i odbijanje sa razlogom dolaze u Fazi 3.");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
