package com.example.recipeapp.ui.shopping;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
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
import com.example.recipeapp.domain.model.ShoppingListItem;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.ui.auth.SessionViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Pregled aktivnih lista za kupovinu (tačka 11).
 */
public class ShoppingListsFragment extends Fragment {
    private FragmentShoppingListsBinding binding;
    private SessionViewModel sessionViewModel;
    private final ShoppingListRepository repository = new ShoppingListRepository();
    private ActiveListsAdapter adapter;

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

        binding.rvShoppingLists.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ActiveListsAdapter(new ActiveListsAdapter.Listener() {
            @Override
            public void onOpen(ShoppingList list) {
                Bundle args = new Bundle();
                args.putString("listId", list.getId());
                Navigation.findNavController(requireActivity(), R.id.nav_host_fragment)
                        .navigate(R.id.shoppingListDetailFragment, args);
            }

            @Override
            public void onArchive(ShoppingList list) {
                list.setArchived(true);
                repository.saveList(requireContext(), list, new ResultCallback<ShoppingListRepository.SaveResult>() {
                    @Override
                    public void onSuccess(ShoppingListRepository.SaveResult data) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "Lista je premeštena u arhivu.", Toast.LENGTH_SHORT).show();
                        loadLists();
                    }

                    @Override
                    public void onError(String message) {
                        if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onDelete(ShoppingList list) {
                confirmDelete(list);
            }
        });
        binding.rvShoppingLists.setAdapter(adapter);

        binding.btnCreateShoppingList.setOnClickListener(v -> showCreateListDialog());
        binding.swipeRefresh.setOnRefreshListener(this::loadLists);

        sessionViewModel.getCurrentUser().observe(getViewLifecycleOwner(), user -> loadLists());
    }

    @Override
    public void onResume() {
        super.onResume();
        loadLists();
    }

    private void loadLists() {
        if (binding == null) return;
        User current = sessionViewModel.getCurrentUser().getValue();
        if (current == null) {
            binding.swipeRefresh.setRefreshing(false);
            binding.tvShoppingEmpty.setVisibility(View.VISIBLE);
            binding.tvShoppingEmpty.setText("Prijavite se da biste kreirali i čuvali liste za kupovinu.");
            adapter.submitList(new ArrayList<>());
            return;
        }
        binding.swipeRefresh.setRefreshing(true);
        repository.getLists(current.getUid(), false, new ResultCallback<List<ShoppingList>>() {
            @Override
            public void onSuccess(List<ShoppingList> data) {
                if (!isAdded() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                adapter.submitList(data);
                binding.tvShoppingEmpty.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
                if (data.isEmpty()) {
                    binding.tvShoppingEmpty.setText("Nemate aktivnih lista za kupovinu. Kreirajte novu iznad ili dodajte iz recepta.");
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

    private void showCreateListDialog() {
        User current = sessionViewModel.getCurrentUser().getValue();
        if (current == null) {
            Toast.makeText(requireContext(), "Prijavite se da biste kreirali listu za kupovinu.", Toast.LENGTH_SHORT).show();
            return;
        }

        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, pad);

        EditText etName = new EditText(requireContext());
        etName.setHint("Naziv liste (npr. Nedeljna nabavka)");
        box.addView(etName);

        MaterialSwitch switchPermanent = new MaterialSwitch(requireContext());
        switchPermanent.setText("Trajno aktivna lista (ne arhivira se automatski)");
        switchPermanent.setPadding(0, pad / 2, 0, pad / 2);
        box.addView(switchPermanent);

        TextView tvPlanned = new TextView(requireContext());
        tvPlanned.setText("Planirana kupovina (podsetnik): nije podešeno");
        box.addView(tvPlanned);

        final Long[] plannedMillis = {null};
        SimpleDateFormat df = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());

        Button btnPickDate = new com.google.android.material.button.MaterialButton(
                requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        btnPickDate.setText("Podesi datum i vreme podsetnika");
        btnPickDate.setOnClickListener(v -> pickDateTime(millis -> {
            plannedMillis[0] = millis;
            tvPlanned.setText("Planirana kupovina: " + df.format(new Date(millis)));
        }));
        box.addView(btnPickDate);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Nova lista za kupovinu")
                .setView(box)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Kreiraj", (d, w) -> {
                    String name = etName.getText().toString().trim();
                    if (TextUtils.isEmpty(name)) {
                        Toast.makeText(requireContext(), "Unesite naziv liste.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    ShoppingList sl = new ShoppingList();
                    sl.setUserId(current.getUid());
                    sl.setName(name);
                    sl.setPermanent(switchPermanent.isChecked());
                    sl.setPlannedDateTimeMillis(plannedMillis[0]);
                    sl.setArchived(false);

                    repository.saveList(requireContext(), sl, new ResultCallback<ShoppingListRepository.SaveResult>() {
                        @Override
                        public void onSuccess(ShoppingListRepository.SaveResult data) {
                            if (!isAdded()) return;
                            Toast.makeText(requireContext(),
                                    plannedMillis[0] != null
                                            ? "Lista kreirana i podsetnik za kupovinu je zakazan!"
                                            : "Lista je kreirana.",
                                    Toast.LENGTH_SHORT).show();
                            loadLists();
                        }

                        @Override
                        public void onError(String message) {
                            if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    private interface OnDateTimePicked {
        void onPicked(long millis);
    }

    private void pickDateTime(OnDateTimePicked listener) {
        Calendar now = Calendar.getInstance();
        new DatePickerDialog(requireContext(), (dp, y, m, d) -> {
            new TimePickerDialog(requireContext(), (tp, hour, min) -> {
                Calendar chosen = Calendar.getInstance();
                chosen.set(y, m, d, hour, min, 0);
                listener.onPicked(chosen.getTimeInMillis());
            }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), true).show();
        }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void confirmDelete(ShoppingList list) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Brisanje liste")
                .setMessage("Obrisati listu \"" + list.getName() + "\"?")
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Obriši", (d, w) ->
                        repository.deleteList(list.getUserId(), list.getId(), new ResultCallback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                if (isAdded()) loadLists();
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

    private static class ActiveListsAdapter extends RecyclerView.Adapter<ActiveListsAdapter.VH> {
        interface Listener {
            void onOpen(ShoppingList list);
            void onArchive(ShoppingList list);
            void onDelete(ShoppingList list);
        }

        private final List<ShoppingList> lists = new ArrayList<>();
        private final Listener listener;
        private final SimpleDateFormat dfDate = new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());
        private final SimpleDateFormat dfDateTime = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());

        ActiveListsAdapter(Listener listener) {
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
            b.tvListTypeBadge.setText(sl.isPermanent() ? "TRAJNA" : "AUTO-ARHIVA");

            String dates = "Kreirano: " + dfDate.format(new Date(sl.getCreatedAt()));
            if (sl.getPlannedDateTimeMillis() != null) {
                dates += " • Planirano: " + dfDateTime.format(new Date(sl.getPlannedDateTimeMillis()));
            }
            b.tvListDates.setText(dates);

            int total = sl.getItems().size();
            int bought = 0;
            for (ShoppingListItem item : sl.getItems()) {
                if (item.isPurchased()) bought++;
            }
            b.tvListProgress.setText("Kupljeno: " + bought + " / " + total + " stavki");

            b.btnActionOne.setText("Arhiviraj");
            b.btnActionOne.setOnClickListener(v -> listener.onArchive(sl));
            b.btnActionTwo.setText("Obriši");
            b.btnActionTwo.setOnClickListener(v -> listener.onDelete(sl));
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
