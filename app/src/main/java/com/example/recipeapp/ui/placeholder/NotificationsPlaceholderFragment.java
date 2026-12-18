package com.example.recipeapp.ui.placeholder;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.recipeapp.data.local.AppDatabase;
import com.example.recipeapp.data.local.entity.LocalNotificationEntity;
import com.example.recipeapp.databinding.FragmentNotificationsPlaceholderBinding;
import com.example.recipeapp.ui.auth.SessionViewModel;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class NotificationsPlaceholderFragment extends Fragment {
    private FragmentNotificationsPlaceholderBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentNotificationsPlaceholderBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.rvNotifications.setLayoutManager(new LinearLayoutManager(requireContext()));

        NotificationSimpleAdapter adapter = new NotificationSimpleAdapter(item ->
                AppDatabase.IO_EXECUTOR.execute(() ->
                        AppDatabase.getInstance(requireContext())
                                .localNotificationDao()
                                .setRead(item.id, !item.isRead)
                ));
        binding.rvNotifications.setAdapter(adapter);

        SessionViewModel sessionVM = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);
        sessionVM.getCurrentUser().observe(getViewLifecycleOwner(), user -> {
            if (user == null) {
                binding.tvNotificationsEmpty.setVisibility(View.VISIBLE);
                binding.tvNotificationsEmpty.setText("Prijavite se da biste videli svoje notifikacije.");
                adapter.submitList(new ArrayList<>());
                return;
            }
            AppDatabase.getInstance(requireContext())
                    .localNotificationDao()
                    .observeForUser(user.getUid())
                    .observe(getViewLifecycleOwner(), list -> {
                        boolean empty = (list == null || list.isEmpty());
                        binding.tvNotificationsEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
                        if (empty) {
                            binding.tvNotificationsEmpty.setText("Trenutno nema sačuvanih notifikacija.");
                        }
                        adapter.submitList(list != null ? list : new ArrayList<>());
                    });
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private interface OnToggleRead {
        void onToggle(LocalNotificationEntity item);
    }

    private static class NotificationSimpleAdapter extends RecyclerView.Adapter<NotificationSimpleAdapter.VH> {
        private final List<LocalNotificationEntity> items = new ArrayList<>();
        private final OnToggleRead listener;
        private final SimpleDateFormat df = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());

        NotificationSimpleAdapter(OnToggleRead listener) {
            this.listener = listener;
        }

        void submitList(List<LocalNotificationEntity> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(android.R.layout.simple_list_item_2, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            LocalNotificationEntity item = items.get(position);
            String prefix = item.isRead ? "[Pročitano] " : "[Novo] ";
            holder.text1.setText(prefix + item.title);
            holder.text2.setText(item.message + " • " + df.format(new Date(item.createdAt)));
            holder.itemView.setOnClickListener(v -> listener.onToggle(item));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final TextView text1;
            final TextView text2;

            VH(@NonNull View itemView) {
                super(itemView);
                text1 = itemView.findViewById(android.R.id.text1);
                text2 = itemView.findViewById(android.R.id.text2);
            }
        }
    }
}
