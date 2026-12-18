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
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.recipeapp.R;

import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.repository.UserRepository;
import com.example.recipeapp.databinding.FragmentFavoritesBinding;
import com.example.recipeapp.domain.model.Recipe;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.ui.auth.SessionViewModel;

import java.util.ArrayList;
import java.util.List;

/**
 * Privatna kolekcija omiljenih recepata prijavljenog korisnika (tačka 2.2).
 */
public class FavoritesFragment extends Fragment {
    private FragmentFavoritesBinding binding;
    private SessionViewModel sessionViewModel;
    private final UserRepository userRepository = new UserRepository();
    private RecipeListAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentFavoritesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionViewModel = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);

        binding.rvFavorites.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new RecipeListAdapter(new RecipeListAdapter.Listener() {
            @Override
            public void onRecipeClick(Recipe recipe) {
                Bundle args = new Bundle();
                args.putString("recipeId", recipe.getId());
                Navigation.findNavController(requireView()).navigate(R.id.recipeDetailFragment, args);
            }

            @Override
            public void onFavoriteToggle(Recipe recipe, boolean currentlyFavorite) {
                removeFromFavorites(recipe);
            }
        });
        binding.rvFavorites.setAdapter(adapter);

        sessionViewModel.getCurrentUser().observe(getViewLifecycleOwner(), user -> {
            if (user == null) {
                binding.tvFavoritesEmpty.setVisibility(View.VISIBLE);
                binding.tvFavoritesEmpty.setText("Prijavite se da biste videli omiljene recepte.");
                adapter.submitList(new ArrayList<>());
                return;
            }
            adapter.setFavoriteIds(user.getFavoriteRecipeIds());
            userRepository.getFavoriteRecipes(user.getFavoriteRecipeIds(), new ResultCallback<List<Recipe>>() {
                @Override
                public void onSuccess(List<Recipe> data) {
                    if (!isAdded() || binding == null) return;
                    adapter.submitList(data);
                    binding.tvFavoritesEmpty.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
                }

                @Override
                public void onError(String message) {
                    if (isAdded()) {
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    }
                }
            });
        });
    }

    private void removeFromFavorites(Recipe recipe) {
        User current = sessionViewModel.getCurrentUser().getValue();
        if (current == null) return;
        userRepository.setFavoriteRecipe(current.getUid(), recipe.getId(), false, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                if (!isAdded()) return;
                List<String> updated = new ArrayList<>(current.getFavoriteRecipeIds());
                updated.remove(recipe.getId());
                current.setFavoriteRecipeIds(updated);
                sessionViewModel.setCurrentUser(current);
                Toast.makeText(requireContext(), "Uklonjeno iz omiljenih.", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String message) {
                if (isAdded()) {
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
