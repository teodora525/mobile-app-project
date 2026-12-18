package com.example.recipeapp.ui.auth;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.repository.AuthRepository;
import com.example.recipeapp.databinding.FragmentRegisterBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class RegisterFragment extends Fragment {
    private FragmentRegisterBinding binding;
    private final AuthRepository authRepository = new AuthRepository();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentRegisterBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnRegister.setOnClickListener(v -> performRegister());
        binding.btnGoLogin.setOnClickListener(v ->
                Navigation.findNavController(v).navigateUp());
    }

    private void performRegister() {
        String username = binding.etUsername.getText() != null ? binding.etUsername.getText().toString() : "";
        String email = binding.etEmail.getText() != null ? binding.etEmail.getText().toString() : "";
        String password = binding.etPassword.getText() != null ? binding.etPassword.getText().toString() : "";
        String confirm = binding.etConfirmPassword.getText() != null ? binding.etConfirmPassword.getText().toString() : "";

        binding.tvError.setVisibility(View.GONE);
        if (!password.equals(confirm)) {
            binding.tvError.setText("Lozinke se ne poklapaju.");
            binding.tvError.setVisibility(View.VISIBLE);
            return;
        }

        setLoading(true);
        authRepository.register(username, email, password, new ResultCallback<String>() {
            @Override
            public void onSuccess(String message) {
                if (!isAdded() || binding == null) return;
                setLoading(false);
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Aktivacija naloga")
                        .setMessage(message)
                        .setPositiveButton("U redu", (d, w) -> {
                            if (binding != null) {
                                Navigation.findNavController(binding.getRoot()).navigateUp();
                            }
                        })
                        .setCancelable(false)
                        .show();
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) return;
                setLoading(false);
                binding.tvError.setText(message);
                binding.tvError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void setLoading(boolean loading) {
        binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnRegister.setEnabled(!loading);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
