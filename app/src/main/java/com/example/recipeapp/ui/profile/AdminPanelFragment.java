package com.example.recipeapp.ui.profile;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.example.recipeapp.R;
import com.example.recipeapp.databinding.FragmentAdminPanelBinding;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.ui.auth.SessionViewModel;
import com.example.recipeapp.ui.placeholder.AdminCatalogPlaceholderFragment;
import com.example.recipeapp.ui.report.AdminReportsStubFragment;
import com.google.android.material.tabs.TabLayoutMediator;

/**
 * Administratorski deo aplikacije — nedostupan običnim korisnicima.
 * Tabovi: Korisnici i uloge (S1), Prijave (S2 - Faza 3), Kategorije/Alergeni (Placeholder S3).
 */
public class AdminPanelFragment extends Fragment {
    private FragmentAdminPanelBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAdminPanelBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SessionViewModel sessionVM = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);
        User current = sessionVM.getCurrentUser().getValue();
        if (current == null || !current.isAdmin()) {
            Toast.makeText(requireContext(), "Pristup dozvoljen samo administratorima.", Toast.LENGTH_SHORT).show();
            Navigation.findNavController(view).navigateUp();
            return;
        }

        binding.viewPagerAdmin.setAdapter(new FragmentStateAdapter(this) {
            @NonNull
            @Override
            public Fragment createFragment(int position) {
                if (position == 0) return new AdminUsersFragment();
                if (position == 1) return new AdminReportsStubFragment();
                return new AdminCatalogPlaceholderFragment();
            }

            @Override
            public int getItemCount() {
                return 3;
            }
        });

        new TabLayoutMediator(binding.tabLayoutAdmin, binding.viewPagerAdmin, (tab, position) -> {
            if (position == 0) tab.setText(R.string.admin_tab_users);
            else if (position == 1) tab.setText(R.string.admin_tab_reports);
            else tab.setText(R.string.admin_tab_catalog);
        }).attach();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
