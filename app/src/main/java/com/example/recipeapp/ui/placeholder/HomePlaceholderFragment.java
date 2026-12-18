package com.example.recipeapp.ui.placeholder;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.recipeapp.R;
import com.example.recipeapp.core.config.DemoConfig;
import com.example.recipeapp.core.util.FirebaseGuard;
import com.example.recipeapp.data.local.AppDatabase;
import com.example.recipeapp.databinding.FragmentHomePlaceholderBinding;
import com.example.recipeapp.ui.auth.SessionViewModel;

public class HomePlaceholderFragment extends Fragment {
    private FragmentHomePlaceholderBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomePlaceholderBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        SessionViewModel sessionVM = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);
        sessionVM.getCurrentUser().observe(getViewLifecycleOwner(), user -> {
            if (user == null) {
                binding.tvSessionSummary.setText("Status: Niste prijavljeni (gost).");
                binding.btnQuickAuth.setText("Prijavi se ili registruj");
            } else {
                String roleLabel = user.isAdmin() ? "Administrator" : "Korisnik";
                binding.tvSessionSummary.setText("Prijavljen: @" + user.getUsername() + " (" + roleLabel + ")");
                binding.btnQuickAuth.setText("Otvori moj profil");
            }
        });

        AppDatabase.getInstance(requireContext())
                .cachedIngredientDao()
                .observeAll()
                .observe(getViewLifecycleOwner(), list -> {
                    int count = list != null ? list.size() : 0;
                    String fb = FirebaseGuard.isConfigured() ? "Firebase povezan" : "Firebase nije povezan";
                    binding.tvSeedInfo.setText(fb + " • Lokalni katalog namirnica (Room): " + count + " stavki");
                });

        binding.switchDemoMode.setChecked(DemoConfig.isFastTimeEnabled(requireContext()));
        binding.switchDemoMode.setOnCheckedChangeListener((buttonView, isChecked) ->
                DemoConfig.setFastTimeEnabled(requireContext(), isChecked));

        binding.btnQuickAuth.setOnClickListener(v -> {
            if (sessionVM.getCurrentUser().getValue() == null) {
                Navigation.findNavController(v).navigate(R.id.loginFragment);
            } else {
                Navigation.findNavController(v).navigate(R.id.profileFragment);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
