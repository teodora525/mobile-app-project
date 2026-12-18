package com.example.recipeapp.ui.auth;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.recipeapp.R;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.repository.AuthRepository;
import com.example.recipeapp.databinding.FragmentResetPasswordBinding;

public class ResetPasswordFragment extends Fragment {
    private FragmentResetPasswordBinding binding;
    private final AuthRepository authRepository = new AuthRepository();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentResetPasswordBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnSendReset.setOnClickListener(v -> {
            String identifier = binding.etIdentifier.getText() != null
                    ? binding.etIdentifier.getText().toString() : "";
            binding.tvStatus.setVisibility(View.GONE);
            binding.progressBar.setVisibility(View.VISIBLE);
            binding.btnSendReset.setEnabled(false);

            authRepository.sendPasswordReset(identifier, new ResultCallback<String>() {
                @Override
                public void onSuccess(String message) {
                    if (!isAdded() || binding == null) return;
                    binding.progressBar.setVisibility(View.GONE);
                    binding.btnSendReset.setEnabled(true);
                    binding.tvStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_ready_text));
                    binding.tvStatus.setText(message);
                    binding.tvStatus.setVisibility(View.VISIBLE);
                }

                @Override
                public void onError(String message) {
                    if (!isAdded() || binding == null) return;
                    binding.progressBar.setVisibility(View.GONE);
                    binding.btnSendReset.setEnabled(true);
                    binding.tvStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_error));
                    binding.tvStatus.setText(message);
                    binding.tvStatus.setVisibility(View.VISIBLE);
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
