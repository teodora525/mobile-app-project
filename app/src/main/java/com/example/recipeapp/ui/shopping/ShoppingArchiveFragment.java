package com.example.recipeapp.ui.shopping;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.recipeapp.R;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.repository.ShoppingListRepository;
import com.example.recipeapp.databinding.FragmentShoppingListsBinding;
import com.example.recipeapp.databinding.ItemShoppingListCardBinding;
import com.example.recipeapp.domain.model.ShoppingList;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.ui.auth.SessionViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Arhiva kupovine (tačka 11.2): pregled starih lista, kloniranje u novu listu i ponovno aktiviranje.
 */
public class ShoppingArchiveFragment extends Fragment {
    private FragmentShoppingListsBinding binding;
    private SessionViewModel sessionViewModel;
    private final ShoppingListRepository repository = new ShoppingListRepository();
    private ArchiveAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentShoppingListsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionViewModel = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);

        binding.btnCreateShoppingList.setVisibility(View.GONE);
        binding.rvShoppingLists.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ArchiveAdapter(new ArchiveAdapter.Listener() {
            @Override
            public void onOpen(ShoppingList list) {
                Bundle args = new Bundle();
                args.putString("listId", list.getId());
                Navigation.findNavController(requireActivity(), R.id.nav_host_fragment)
                        .navigate(R.id.shoppingListDetailFragment, args);
            }

            @Override
            public void onClone(ShoppingList list) {
                promptCloneList(list);
            }

            @Override
            public void onReactivate(ShoppingList list) {
                repository.reactivateList(requireContext(), list, new ResultCallback<ShoppingListRepository.SaveResult>() {
                    @Override
                    public void onSuccess(ShoppingListRepository.SaveResult data) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "Lista \"" + list.getName() + "\" je ponovo aktivirana!", Toast.LENGTH_SHORT).show();
                        loadArchive();
                    }

                    @Override
                    public void onError(String message) {
                        if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
        binding.rvShoppingLists.setAdapter(adapter);

        binding.swipeRefresh.setOnRefreshListener(this::loadArchive);
        sessionViewModel.getCurrentUser().observe(getViewLifecycleOwner(), u -> loadArchive());
    }

    @Override
    public void onResume() {
        super.onResume();
        loadArchive();
    }

    private void loadArchive() {
        if (binding == null) return;
        User current = sessionViewModel.getCurrentUser().getValue();
        if (current == null) {
            binding.swipeRefresh.setRefreshing(false);
            binding.tvShoppingEmpty.setVisibility(View.VISIBLE);
            binding.tvShoppingEmpty.setText("Prijavite se da biste videli arhivu kupovine.");
            adapter.submitList(new ArrayList<>());
            return;
        }
        binding.swipeRefresh.setRefreshing(true);
        repository.getLists(current.getUid(), true, new ResultCallback<List<ShoppingList>>() {
            @Override
            public void onSuccess(List<ShoppingList> data) {
                if (!isAdded() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                adapter.submitList(data);
                binding.tvShoppingEmpty.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
                if (data.isEmpty()) {
                    binding.tvShoppingEmpty.setText("Arhiva kupovine je trenutno prazna.");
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

    private void promptCloneList(ShoppingList archived) {
        EditText et = new EditText(requireContext());
        et.setText(archived.getName() + " (nova)");
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        et.setPadding(pad, pad, pad, pad);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Napravi novu listu na osnovu stare")
                .setView(et)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Kreiraj", (d, w) ->
                        repository.cloneFromArchived(requireContext(), archived, et.getText().toString(),
                                new ResultCallback<ShoppingListRepository.SaveResult>() {
                                    @Override
                                    public void onSuccess(ShoppingListRepository.SaveResult data) {
                                        if (!isAdded()) return;
                                        Toast.makeText(requireContext(),
                                                "Nova aktivna lista \"" + data.list.getName() + "\" je kreirana!",
                                                Toast.LENGTH_SHORT).show();
                                    }

                                    @Override
                                    public void onError(String message) {
                                        if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                                    }
                                }))
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private static class ArchiveAdapter extends RecyclerView.Adapter<ArchiveAdapter.VH> {
        interface Listener {
            void onOpen(ShoppingList list);
            void onClone(ShoppingList list);
            void onReactivate(ShoppingList list);
        }

        private final List<ShoppingList> lists = new ArrayList<>();
        private final Listener listener;
        private final SimpleDateFormat dfDate = new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());

        ArchiveAdapter(Listener listener) {
            this.listener = listener;
        }

        void submitList(List<ShoppingList> data) {
            lists.clear();
            if (data != null) lists.addAll(data);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemShoppingListCardBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            ShoppingList sl = lists.get(position);
            ItemShoppingListCardBinding b = holder.binding;

            b.tvListName.setText(sl.getName());
            b.tvListTypeBadge.setText("ARHIVIRANA");
            b.tvListDates.setText("Kreirano: " + dfDate.format(new Date(sl.getCreatedAt())));
            b.tvListProgress.setText("Ukupno namirnica: " + sl.getItems().size());

            b.btnActionOne.setText("Nova iz ove");
            b.btnActionOne.setOnClickListener(v -> listener.onClone(sl));
            b.btnActionTwo.setText("Aktiviraj");
            b.btnActionTwo.setOnClickListener(v -> listener.onReactivate(sl));
            b.getRoot().setOnClickListener(v -> listener.onOpen(sl));
        }

        @Override
        public int getItemCount() {
            return lists.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final ItemShoppingListCardBinding binding;

            VH(ItemShoppingListCardBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }
}
