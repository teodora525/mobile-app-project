package com.example.recipeapp.ui.profile;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.recipeapp.R;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.repository.UserRepository;
import com.example.recipeapp.databinding.FragmentAdminUsersBinding;
import com.example.recipeapp.databinding.ItemAdminUserBinding;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.ui.auth.SessionViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Omogućava administratoru da dodeli (ili ukloni) administratorsku ulogu drugim korisnicima (tačka 1).
 */
public class AdminUsersFragment extends Fragment {
    private FragmentAdminUsersBinding binding;
    private final UserRepository userRepository = new UserRepository();
    private AdminUserAdapter adapter;
    private String currentAdminUid = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAdminUsersBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SessionViewModel sessionVM = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);
        User current = sessionVM.getCurrentUser().getValue();
        if (current != null && current.getUid() != null) {
            currentAdminUid = current.getUid();
        }

        binding.rvUsers.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new AdminUserAdapter(currentAdminUid, this::confirmToggleRole);
        binding.rvUsers.setAdapter(adapter);

        loadUsers();
    }

    private void loadUsers() {
        binding.progressBar.setVisibility(View.VISIBLE);
        userRepository.getAllUsers(new ResultCallback<List<User>>() {
            @Override
            public void onSuccess(List<User> data) {
                if (!isAdded() || binding == null) return;
                binding.progressBar.setVisibility(View.GONE);
                adapter.submitList(data);
                binding.tvEmpty.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) return;
                binding.progressBar.setVisibility(View.GONE);
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void confirmToggleRole(User targetUser) {
        boolean makeAdmin = !targetUser.isAdmin();
        String newRole = makeAdmin ? User.ROLE_ADMIN : User.ROLE_USER;
        String msg = makeAdmin
                ? "Dodeli administratorsku ulogu korisniku @" + targetUser.getUsername() + "?"
                : "Ukloni administratorsku ulogu korisniku @" + targetUser.getUsername() + "?";

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Promena uloge")
                .setMessage(msg)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Potvrdi", (d, w) ->
                        userRepository.setUserRole(targetUser.getUid(), newRole, new ResultCallback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(), "Uloga uspešno ažurirana.", Toast.LENGTH_SHORT).show();
                                loadUsers();
                            }

                            @Override
                            public void onError(String message) {
                                if (isAdded()) {
                                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                                }
                            }
                        }))
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private interface OnRoleAction {
        void onToggle(User user);
    }

    private static class AdminUserAdapter extends RecyclerView.Adapter<AdminUserAdapter.VH> {
        private final List<User> users = new ArrayList<>();
        private final String currentUid;
        private final OnRoleAction listener;

        AdminUserAdapter(String currentUid, OnRoleAction listener) {
            this.currentUid = currentUid;
            this.listener = listener;
        }

        void submitList(List<User> list) {
            users.clear();
            users.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ItemAdminUserBinding b = ItemAdminUserBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false);
            return new VH(b);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            User u = users.get(position);
            ItemAdminUserBinding b = holder.binding;
            b.tvUserName.setText("@" + u.getUsername());
            b.tvUserEmail.setText(u.getEmail());

            if (u.isAdmin()) {
                b.tvUserRole.setText("ADMIN");
                b.tvUserRole.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.md_theme_primary));
                b.btnToggleAdmin.setText("Ukloni Admin");
            } else {
                b.tvUserRole.setText("KORISNIK");
                b.tvUserRole.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.md_theme_secondary));
                b.btnToggleAdmin.setText("Dodeli Admin");
            }

            boolean isSelf = currentUid.equals(u.getUid());
            b.btnToggleAdmin.setEnabled(!isSelf);
            b.btnToggleAdmin.setOnClickListener(v -> listener.onToggle(u));
        }

        @Override
        public int getItemCount() {
            return users.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final ItemAdminUserBinding binding;

            VH(ItemAdminUserBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }
}
