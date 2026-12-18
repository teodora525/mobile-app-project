package com.example.recipeapp;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;

import com.example.recipeapp.core.util.FirebaseGuard;
import com.example.recipeapp.databinding.ActivityMainBinding;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.ui.auth.SessionViewModel;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private NavController navController;
    private SessionViewModel sessionViewModel;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        sessionViewModel = new ViewModelProvider(this).get(SessionViewModel.class);

        // Baner ako google-services.json još nije dodat
        binding.tvFirebaseBanner.setVisibility(FirebaseGuard.isConfigured() ? View.GONE : View.VISIBLE);

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment != null) {
            navController = navHostFragment.getNavController();
            Set<Integer> topLevelIds = new HashSet<>(Arrays.asList(
                    R.id.homePlaceholderFragment,
                    R.id.searchFragment,
                    R.id.pantryHubFragment,
                    R.id.mapPlaceholderFragment,
                    R.id.profileFragment
            ));
            AppBarConfiguration appBarConfig = new AppBarConfiguration.Builder(topLevelIds).build();
            NavigationUI.setupWithNavController(binding.topAppBar, navController, appBarConfig);
            NavigationUI.setupWithNavController(binding.bottomNavigation, navController);

            // Sakrij bottom nav na Auth ekranima i Režimu kuvanja; sakrij topBar u Režimu kuvanja
            navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
                int id = destination.getId();
                boolean isCooking = (id == R.id.cookingModeFragment);
                boolean hideBottom = isCooking
                        || id == R.id.loginFragment
                        || id == R.id.registerFragment
                        || id == R.id.resetPasswordFragment;
                binding.bottomNavigation.setVisibility(hideBottom ? View.GONE : View.VISIBLE);
                binding.appBarLayout.setVisibility(isCooking ? View.GONE : View.VISIBLE);
                int bottomMargin = hideBottom ? 0 : getResources().getDimensionPixelSize(R.dimen.bottom_nav_height);
                android.view.ViewGroup.MarginLayoutParams lp =
                        (android.view.ViewGroup.MarginLayoutParams) binding.navHostFragment.getLayoutParams();
                if (lp.bottomMargin != bottomMargin) {
                    lp.bottomMargin = bottomMargin;
                    binding.navHostFragment.setLayoutParams(lp);
                }
            });
        }

        binding.topAppBar.setOnMenuItemClickListener(this::onTopMenuItemClick);

        sessionViewModel.getCurrentUser().observe(this, this::updateAdminMenuVisibility);
        sessionViewModel.refreshSession();

        requestNotificationPermissionIfNeeded();
    }

    private void updateAdminMenuVisibility(User user) {
        MenuItem adminItem = binding.topAppBar.getMenu().findItem(R.id.action_admin);
        if (adminItem != null) {
            adminItem.setVisible(user != null && user.isAdmin());
        }
    }

    private boolean onTopMenuItemClick(MenuItem item) {
        if (navController == null) return false;
        int id = item.getItemId();
        if (id == R.id.action_notifications) {
            navController.navigate(R.id.notificationsPlaceholderFragment);
            return true;
        } else if (id == R.id.action_admin) {
            User current = sessionViewModel.getCurrentUser().getValue();
            if (current != null && current.isAdmin()) {
                navController.navigate(R.id.adminPanelFragment);
            }
            return true;
        }
        return false;
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
    }
}
