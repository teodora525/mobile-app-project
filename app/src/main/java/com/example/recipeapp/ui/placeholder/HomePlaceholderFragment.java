package com.example.recipeapp.ui.placeholder;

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
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.recipeapp.R;
import com.example.recipeapp.core.config.DemoConfig;
import com.example.recipeapp.core.util.FirebaseGuard;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.local.AppDatabase;
import com.example.recipeapp.data.repository.RecipeRepository;
import com.example.recipeapp.data.repository.UserRepository;
import com.example.recipeapp.databinding.FragmentHomePlaceholderBinding;
import com.example.recipeapp.domain.model.Recipe;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.ui.auth.SessionViewModel;
import com.example.recipeapp.ui.profile.RecipeListAdapter;

import java.util.ArrayList;
import java.util.List;

public class HomePlaceholderFragment extends Fragment {
    private FragmentHomePlaceholderBinding binding;
    private final RecipeRepository recipeRepository = new RecipeRepository();
    private final UserRepository userRepository = new UserRepository();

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

        binding.rvQuickRecipes.setLayoutManager(new LinearLayoutManager(requireContext()));
        RecipeListAdapter adapter = new RecipeListAdapter(new RecipeListAdapter.Listener() {
            @Override
            public void onRecipeClick(Recipe recipe) {
                Bundle args = new Bundle();
                args.putString("recipeId", recipe.getId());
                Navigation.findNavController(requireView()).navigate(R.id.recipeDetailFragment, args);
            }

            @Override
            public void onFavoriteToggle(Recipe recipe, boolean currentlyFavorite) {
                User current = sessionVM.getCurrentUser().getValue();
                if (current == null) {
                    Toast.makeText(requireContext(), "Prijavite se za omiljene recepte.", Toast.LENGTH_SHORT).show();
                    return;
                }
                boolean next = !currentlyFavorite;
                userRepository.setFavoriteRecipe(current.getUid(), recipe.getId(), next, new ResultCallback<Void>() {
                    @Override
                    public void onSuccess(Void data) {
                        if (!isAdded()) return;
                        List<String> updated = new ArrayList<>(current.getFavoriteRecipeIds());
                        if (next) {
                            if (!updated.contains(recipe.getId())) updated.add(recipe.getId());
                        } else {
                            updated.remove(recipe.getId());
                        }
                        current.setFavoriteRecipeIds(updated);
                        sessionVM.setCurrentUser(current);
                    }

                    @Override
                    public void onError(String message) {
                        if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
        binding.rvQuickRecipes.setAdapter(adapter);

        sessionVM.getCurrentUser().observe(getViewLifecycleOwner(), user -> {
            if (user == null) {
                binding.tvSessionSummary.setText("Status: Niste prijavljeni (gost).");
                binding.btnQuickAuth.setText("Prijavi se ili registruj");
                adapter.setFavoriteIds(null);
                adapter.setShowFavoriteButton(false);
            } else {
                String roleLabel = user.isAdmin() ? "Administrator" : "Korisnik";
                binding.tvSessionSummary.setText("Prijavljen: @" + user.getUsername() + " (" + roleLabel + ")");
                binding.btnQuickAuth.setText("Otvori moj profil");
                adapter.setFavoriteIds(user.getFavoriteRecipeIds());
                adapter.setShowFavoriteButton(true);
            }
        });

        recipeRepository.getAllRecipes(new ResultCallback<List<Recipe>>() {
            @Override
            public void onSuccess(List<Recipe> data) {
                if (!isAdded() || binding == null) return;
                adapter.submitList(data);
            }

            @Override
            public void onError(String message) {
                // fallback already handled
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
