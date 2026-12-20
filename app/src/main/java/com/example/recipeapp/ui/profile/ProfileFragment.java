package com.example.recipeapp.ui.profile;

import android.os.Bundle;
import android.text.TextUtils;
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
import com.example.recipeapp.core.util.ImageUtils;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.repository.RecipeRepository;
import com.example.recipeapp.data.repository.UserRepository;
import com.example.recipeapp.databinding.FragmentProfileBinding;
import com.example.recipeapp.domain.model.Recipe;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.ui.auth.SessionViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Prikazuje sopstveni ili tuđi javni korisnički profil (tačke 2, 2.1, 2.2).
 */
public class ProfileFragment extends Fragment {
    private FragmentProfileBinding binding;
    private SessionViewModel sessionViewModel;
    private final UserRepository userRepository = new UserRepository();
    private final RecipeRepository recipeRepository = new RecipeRepository();
    private RecipeListAdapter recipeAdapter;

    @Nullable
    private String requestedUserId;
    @Nullable
    private User displayedUser;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionViewModel = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);

        if (getArguments() != null) {
            requestedUserId = getArguments().getString("userId", null);
        }

        binding.rvUserRecipes.setLayoutManager(new LinearLayoutManager(requireContext()));
        recipeAdapter = new RecipeListAdapter(new RecipeListAdapter.Listener() {
            @Override
            public void onRecipeClick(Recipe recipe) {
                Bundle args = new Bundle();
                args.putString("recipeId", recipe.getId());
                Navigation.findNavController(requireView()).navigate(R.id.recipeDetailFragment, args);
            }

            @Override
            public void onFavoriteToggle(Recipe recipe, boolean currentlyFavorite) {
                toggleFavorite(recipe, currentlyFavorite);
            }

            @Override
            public void onEditClick(Recipe recipe) {
                Bundle args = new Bundle();
                args.putString("mode", "EDIT");
                args.putString("recipeId", recipe.getId());
                Navigation.findNavController(requireView()).navigate(R.id.recipeFormFragment, args);
            }

            @Override
            public void onDeleteClick(Recipe recipe) {
                confirmDeleteRecipe(recipe);
            }
        });
        binding.rvUserRecipes.setAdapter(recipeAdapter);

        binding.btnGuestLogin.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.loginFragment));
        binding.btnGuestRegister.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.registerFragment));

        binding.btnEditProfile.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.editProfileFragment));
        binding.btnFavorites.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.favoritesFragment));
        binding.btnChangePassword.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.changePasswordFragment));
        binding.btnMyReports.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.myReportsFragment));
        binding.btnLogout.setOnClickListener(v -> confirmLogout());
        binding.btnAddRecipe.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString("mode", "CREATE");
            Navigation.findNavController(v).navigate(R.id.recipeFormFragment, args);
        });

        binding.swipeRefresh.setOnRefreshListener(this::reloadProfile);

        sessionViewModel.getCurrentUser().observe(getViewLifecycleOwner(), currentUser -> {
            if (currentUser != null) {
                recipeAdapter.setFavoriteIds(currentUser.getFavoriteRecipeIds());
                recipeAdapter.setShowFavoriteButton(true);
            } else {
                recipeAdapter.setFavoriteIds(null);
                recipeAdapter.setShowFavoriteButton(false);
            }

            if (TextUtils.isEmpty(requestedUserId)) {
                // Sopstveni profil
                if (currentUser == null) {
                    binding.layoutGuest.setVisibility(View.VISIBLE);
                    binding.layoutProfileContent.setVisibility(View.GONE);
                } else {
                    binding.layoutGuest.setVisibility(View.GONE);
                    binding.layoutProfileContent.setVisibility(View.VISIBLE);
                    bindUser(currentUser, true);
                    loadRecipesForUser(currentUser.getUid());
                }
            } else {
                // Tuđi javni profil (ili sopstveni otvoren preko ID-a)
                boolean isOwn = currentUser != null && requestedUserId.equals(currentUser.getUid());
                loadPublicUser(requestedUserId, isOwn);
            }
        });
    }

    private void reloadProfile() {
        if (TextUtils.isEmpty(requestedUserId)) {
            sessionViewModel.refreshSession();
            binding.swipeRefresh.setRefreshing(false);
        } else {
            User current = sessionViewModel.getCurrentUser().getValue();
            boolean isOwn = current != null && requestedUserId.equals(current.getUid());
            loadPublicUser(requestedUserId, isOwn);
        }
    }

    private void loadPublicUser(String uid, boolean isOwn) {
        userRepository.getUserById(uid, new ResultCallback<User>() {
            @Override
            public void onSuccess(User user) {
                if (!isAdded() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                binding.layoutGuest.setVisibility(View.GONE);
                binding.layoutProfileContent.setVisibility(View.VISIBLE);
                bindUser(user, isOwn);
                loadRecipesForUser(user.getUid());
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void bindUser(User user, boolean isOwn) {
        this.displayedUser = user;
        ImageUtils.loadImage(binding.ivAvatar, user.getProfileImageUrl(), R.drawable.ic_profile);
        binding.tvUsername.setText("@" + user.getUsername());
        binding.tvAdminBadge.setVisibility(user.isAdmin() ? View.VISIBLE : View.GONE);
        String region = !TextUtils.isEmpty(user.getRegion()) ? user.getRegion() : "Region nije naveden";
        binding.tvRegion.setText("Region: " + region);
        binding.tvRecipeCount.setText("Objavljenih recepata: " + user.getPublishedRecipesCount());

        if (!TextUtils.isEmpty(user.getBio())) {
            binding.tvBio.setVisibility(View.VISIBLE);
            binding.tvBio.setText(user.getBio());
        } else {
            binding.tvBio.setVisibility(View.GONE);
        }

        binding.layoutOwnActions.setVisibility(isOwn ? View.VISIBLE : View.GONE);
        binding.btnAddRecipe.setVisibility(isOwn ? View.VISIBLE : View.GONE);
        binding.tvRecipesSectionTitle.setText(isOwn ? R.string.profile_my_recipes : R.string.profile_user_recipes);
        recipeAdapter.setShowOwnerActions(isOwn);
    }

    private void loadRecipesForUser(String uid) {
        userRepository.getRecipesByAuthor(uid, new ResultCallback<List<Recipe>>() {
            @Override
            public void onSuccess(List<Recipe> data) {
                if (!isAdded() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                recipeAdapter.submitList(data);
                binding.tvRecipesEmpty.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
                if (displayedUser != null) {
                    binding.tvRecipeCount.setText("Objavljenih recepata: " + data.size());
                }
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void toggleFavorite(Recipe recipe, boolean currentlyFavorite) {
        User current = sessionViewModel.getCurrentUser().getValue();
        if (current == null) {
            Toast.makeText(requireContext(), "Prijavite se da biste sačuvali omiljene recepte.", Toast.LENGTH_SHORT).show();
            return;
        }
        boolean nextState = !currentlyFavorite;
        userRepository.setFavoriteRecipe(current.getUid(), recipe.getId(), nextState, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                if (!isAdded()) return;
                List<String> updated = new ArrayList<>(current.getFavoriteRecipeIds());
                if (nextState) {
                    if (!updated.contains(recipe.getId())) updated.add(recipe.getId());
                } else {
                    updated.remove(recipe.getId());
                }
                current.setFavoriteRecipeIds(updated);
                sessionViewModel.setCurrentUser(current);
                Toast.makeText(requireContext(),
                        nextState ? "Dodato u omiljene." : "Uklonjeno iz omiljenih.",
                        Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String message) {
                if (isAdded()) {
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void confirmDeleteRecipe(Recipe recipe) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Brisanje recepta")
                .setMessage("Da li ste sigurni da želite da obrišete recept \"" + recipe.getTitle() + "\"?")
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Obriši", (d, w) ->
                        recipeRepository.deleteRecipe(recipe, new ResultCallback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(), "Recept je obrisan.", Toast.LENGTH_SHORT).show();
                                reloadProfile();
                            }

                            @Override
                            public void onError(String message) {
                                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                            }
                        }))
                .show();
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Odjava")
                .setMessage("Da li ste sigurni da želite da se odjavite?")
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_logout, (d, w) -> {
                    sessionViewModel.logout();
                    Toast.makeText(requireContext(), "Uspešno ste se odjavili.", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
