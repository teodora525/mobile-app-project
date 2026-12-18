package com.example.recipeapp.ui.profile;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.repository.AuthRepository;
import com.example.recipeapp.databinding.FragmentChangePasswordBinding;

public class ChangePasswordFragment extends Fragment {
    private FragmentChangePasswordBinding binding;
    private final AuthRepository authRepository = new AuthRepository();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentChangePasswordBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnUpdatePassword.setOnClickListener(v -> {
            String currentPass = binding.etCurrentPassword.getText() != null
                    ? binding.etCurrentPassword.getText().toString() : "";
            String newPass = binding.etNewPassword.getText() != null
                    ? binding.etNewPassword.getText().toString() : "";
            String confirmPass = binding.etConfirmNewPassword.getText() != null
                    ? binding.etConfirmNewPassword.getText().toString() : "";

            binding.tvError.setVisibility(View.GONE);
            if (!newPass.equals(confirmPass)) {
                binding.tvError.setText("Nove lozinke se ne poklapaju.");
                binding.tvError.setVisibility(View.VISIBLE);
                return;
            }

            binding.progressBar.setVisibility(View.VISIBLE);
            binding.btnUpdatePassword.setEnabled(false);

            authRepository.changePassword(currentPass, newPass, new ResultCallback<String>() {
                @Override
                public void onSuccess(String message) {
                    if (!isAdded() || binding == null) return;
                    binding.progressBar.setVisibility(View.GONE);
                    binding.btnUpdatePassword.setEnabled(true);
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    Navigation.findNavController(binding.getRoot()).navigateUp();
                }

                @Override
                public void onError(String message) {
                    if (!isAdded() || binding == null) return;
                    binding.progressBar.setVisibility(View.GONE);
                    binding.btnUpdatePassword.setEnabled(true);
                    binding.tvError.setText(message);
                    binding.tvError.setVisibility(View.VISIBLE);
                }
            });
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
