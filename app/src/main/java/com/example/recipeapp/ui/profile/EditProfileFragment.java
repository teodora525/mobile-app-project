package com.example.recipeapp.ui.profile;

import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.recipeapp.R;
import com.example.recipeapp.core.util.ImageUtils;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.local.AppDatabase;
import com.example.recipeapp.data.repository.UserRepository;
import com.example.recipeapp.databinding.FragmentEditProfileBinding;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.ui.auth.SessionViewModel;

public class EditProfileFragment extends Fragment {
    private FragmentEditProfileBinding binding;
    private SessionViewModel sessionViewModel;
    private final UserRepository userRepository = new UserRepository();

    @Nullable
    private String selectedPhotoDataUri;

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::handlePickedImage);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentEditProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionViewModel = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);

        User current = sessionViewModel.getCurrentUser().getValue();
        if (current == null) {
            Navigation.findNavController(view).navigateUp();
            return;
        }

        selectedPhotoDataUri = current.getProfileImageUrl();
        ImageUtils.loadImage(binding.ivEditAvatar, selectedPhotoDataUri, R.drawable.ic_profile);
        binding.etUsernameReadOnly.setText(current.getUsername());
        binding.etRegion.setText(current.getRegion());
        binding.etBio.setText(current.getBio());

        binding.btnPickPhoto.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        binding.btnSaveProfile.setOnClickListener(v -> saveChanges(current));
    }

    private void handlePickedImage(@Nullable Uri uri) {
        if (uri == null || !isAdded()) return;
        binding.progressBar.setVisibility(View.VISIBLE);
        AppDatabase.IO_EXECUTOR.execute(() -> {
            String dataUri = ImageUtils.uriToBase64DataUri(requireContext(), uri);
            if (!isAdded()) return;
            requireActivity().runOnUiThread(() -> {
                if (binding == null) return;
                binding.progressBar.setVisibility(View.GONE);
                if (dataUri != null) {
                    selectedPhotoDataUri = dataUri;
                    ImageUtils.loadImage(binding.ivEditAvatar, dataUri, R.drawable.ic_profile);
                } else {
                    Toast.makeText(requireContext(), "Nije moguće učitati izabranu sliku.", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void saveChanges(User current) {
        String region = binding.etRegion.getText() != null ? binding.etRegion.getText().toString().trim() : "";
        String bio = binding.etBio.getText() != null ? binding.etBio.getText().toString().trim() : "";

        binding.progressBar.setVisibility(View.VISIBLE);
        binding.btnSaveProfile.setEnabled(false);

        userRepository.updateProfile(current.getUid(), selectedPhotoDataUri, region, bio, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                if (!isAdded() || binding == null) return;
                binding.progressBar.setVisibility(View.GONE);
                binding.btnSaveProfile.setEnabled(true);

                current.setRegion(region);
                current.setBio(bio);
                if (selectedPhotoDataUri != null) {
                    current.setProfileImageUrl(selectedPhotoDataUri);
                }
                sessionViewModel.setCurrentUser(current);

                Toast.makeText(requireContext(), "Profil je uspešno sačuvan.", Toast.LENGTH_SHORT).show();
                Navigation.findNavController(binding.getRoot()).navigateUp();
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) return;
                binding.progressBar.setVisibility(View.GONE);
                binding.btnSaveProfile.setEnabled(true);
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
