package com.example.recipeapp.ui.auth;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavOptions;
import androidx.navigation.Navigation;

import com.example.recipeapp.R;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.repository.AuthRepository;
import com.example.recipeapp.databinding.FragmentLoginBinding;
import com.example.recipeapp.domain.model.User;

public class LoginFragment extends Fragment {
    private FragmentLoginBinding binding;
    private final AuthRepository authRepository = new AuthRepository();
    private SessionViewModel sessionViewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentLoginBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionViewModel = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);

        binding.btnLogin.setOnClickListener(v -> performLogin());
        binding.btnGoRegister.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.registerFragment));
        binding.btnForgotPassword.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.resetPasswordFragment));
        binding.btnResendVerification.setOnClickListener(v -> resendVerification());
    }

    private void performLogin() {
        String identifier = binding.etIdentifier.getText() != null
                ? binding.etIdentifier.getText().toString() : "";
        String password = binding.etPassword.getText() != null
                ? binding.etPassword.getText().toString() : "";

        binding.tvError.setVisibility(View.GONE);
        binding.btnResendVerification.setVisibility(View.GONE);
        setLoading(true);

        authRepository.login(identifier, password, new ResultCallback<User>() {
            @Override
            public void onSuccess(User user) {
                if (!isAdded() || binding == null) return;
                setLoading(false);
                sessionViewModel.setCurrentUser(user);
                Toast.makeText(requireContext(), "Dobrodošli, @" + user.getUsername() + "!", Toast.LENGTH_SHORT).show();
                NavOptions opts = new NavOptions.Builder()
                        .setPopUpTo(R.id.loginFragment, true)
                        .build();
                Navigation.findNavController(binding.getRoot()).navigate(R.id.profileFragment, null, opts);
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) return;
                setLoading(false);
                if ("EMAIL_NOT_VERIFIED".equals(message)) {
                    binding.tvError.setText("Nalog nije aktiviran. Otvorite aktivacioni mejl poslat na vašu email adresu.");
                    binding.tvError.setVisibility(View.VISIBLE);
                    binding.btnResendVerification.setVisibility(View.VISIBLE);
                } else {
                    binding.tvError.setText(message);
                    binding.tvError.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void resendVerification() {
        setLoading(true);
        authRepository.resendVerificationEmail(new ResultCallback<String>() {
            @Override
            public void onSuccess(String data) {
                if (!isAdded() || binding == null) return;
                setLoading(false);
                binding.btnResendVerification.setVisibility(View.GONE);
                Toast.makeText(requireContext(), data, Toast.LENGTH_LONG).show();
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
        binding.btnLogin.setEnabled(!loading);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
