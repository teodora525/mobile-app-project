package com.example.recipeapp.ui.pantry;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.example.recipeapp.databinding.FragmentPantryHubBinding;
import com.example.recipeapp.ui.shopping.ShoppingArchiveFragment;
import com.example.recipeapp.ui.shopping.ShoppingListsFragment;
import com.google.android.material.tabs.TabLayoutMediator;

/**
 * Centralni tab "Namirnice" sa 3 pod-ekrana:
 * 1. Moje namirnice (offline-first + bar-kod, tačke 10 i 10.1)
 * 2. Liste za kupovinu (aktivne liste, tačke 11 i 11.1)
 * 3. Arhiva kupovine (tačka 11.2)
 */
public class PantryHubFragment extends Fragment {
    private FragmentPantryHubBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPantryHubBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.viewPagerPantryHub.setAdapter(new FragmentStateAdapter(this) {
            @NonNull
            @Override
            public Fragment createFragment(int position) {
                if (position == 0) return new PantryListFragment();
                if (position == 1) return new ShoppingListsFragment();
                return new ShoppingArchiveFragment();
            }

            @Override
            public int getItemCount() {
                return 3;
            }
        });

        new TabLayoutMediator(binding.tabLayoutPantryHub, binding.viewPagerPantryHub, (tab, position) -> {
            if (position == 0) tab.setText("Moje namirnice");
            else if (position == 1) tab.setText("Kupovina");
            else tab.setText("Arhiva");
        }).attach();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
