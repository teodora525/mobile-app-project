package com.example.recipeapp.ui.report;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.recipeapp.R;
import com.example.recipeapp.core.util.ImageUtils;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.repository.ReportRepository;
import com.example.recipeapp.databinding.FragmentReportsListBinding;
import com.example.recipeapp.databinding.ItemReportCardBinding;
import com.example.recipeapp.domain.model.ContentReport;
import com.example.recipeapp.domain.model.User;
import com.example.recipeapp.ui.auth.SessionViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Administratorsko upravljanje prijavama (tačka 9.1):
 * - Pregled aktivnih (novih) i obrađenih prijava
 * - Prihvatanje uz uklanjanje sadržaja i notifikaciju korisniku
 * - Odbijanje uz obavezan unos razloga odbijenice i notifikaciju korisniku
 */
public class AdminReportsFragment extends Fragment {
    private FragmentReportsListBinding binding;
    private SessionViewModel sessionViewModel;
    private final ReportRepository reportRepository = new ReportRepository();

    private List<ContentReport> allReports = new ArrayList<>();
    private AdminReportsAdapter adapter;
    private int filterMode = 0; // 0 = NEW, 1 = PROCESSED, 2 = ALL

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentReportsListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionViewModel = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);

        binding.chipGroupReportFilter.setVisibility(View.VISIBLE);
        binding.chipFilterActive.setOnClickListener(v -> {
            filterMode = 0;
            applyFilter();
        });
        binding.chipFilterProcessed.setOnClickListener(v -> {
            filterMode = 1;
            applyFilter();
        });
        binding.chipFilterAll.setOnClickListener(v -> {
            filterMode = 2;
            applyFilter();
        });

        binding.rvReports.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new AdminReportsAdapter(new AdminReportsAdapter.Listener() {
            @Override
            public void onInspect(ContentReport report) {
                if (TextUtils.isEmpty(report.getRecipeId()) || binding == null) return;
                Bundle args = new Bundle();
                args.putString("recipeId", report.getRecipeId());
                Navigation.findNavController(requireActivity(), R.id.nav_host_fragment)
                        .navigate(R.id.recipeDetailFragment, args);
            }

            @Override
            public void onAccept(ContentReport report) {
                confirmAcceptReport(report);
            }

            @Override
            public void onReject(ContentReport report) {
                showRejectDialog(report);
            }
        });
        binding.rvReports.setAdapter(adapter);

        binding.swipeRefresh.setOnRefreshListener(this::loadAllReports);
        loadAllReports();
    }

    private void loadAllReports() {
        binding.swipeRefresh.setRefreshing(true);
        reportRepository.getAllReports(new ResultCallback<List<ContentReport>>() {
            @Override
            public void onSuccess(List<ContentReport> data) {
                if (!isAdded() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                allReports = data != null ? data : new ArrayList<>();
                applyFilter();
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void applyFilter() {
        List<ContentReport> filtered = new ArrayList<>();
        for (ContentReport r : allReports) {
            boolean isNew = ContentReport.STATUS_NEW.equals(r.getStatus());
            if (filterMode == 0 && isNew) filtered.add(r);
            else if (filterMode == 1 && !isNew) filtered.add(r);
            else if (filterMode == 2) filtered.add(r);
        }
        adapter.submitList(filtered);
        binding.tvReportsEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void confirmAcceptReport(ContentReport report) {
        User admin = sessionViewModel.getCurrentUser().getValue();
        if (admin == null || !admin.isAdmin()) return;

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Prihvati prijavu i ukloni sadržaj?")
                .setMessage("Prihvatanjem ove prijave ukloniće se prijavljeni "
                        + ReportRepository.targetLabel(report.getTargetType())
                        + " i korisnik @" + report.getReporterUsername() + " će dobiti sistemsku notifikaciju.")
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Prihvati i ukloni", (d, w) ->
                        reportRepository.acceptReport(requireContext(), report, admin.getUid(), true,
                                new ResultCallback<Void>() {
                                    @Override
                                    public void onSuccess(Void data) {
                                        if (!isAdded()) return;
                                        Toast.makeText(requireContext(),
                                                "Prijava prihvaćena, sadržaj uklonjen i notifikacija poslata.",
                                                Toast.LENGTH_LONG).show();
                                        loadAllReports();
                                    }

                                    @Override
                                    public void onError(String message) {
                                        if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                                    }
                                }))
                .show();
    }

    private void showRejectDialog(ContentReport report) {
        User admin = sessionViewModel.getCurrentUser().getValue();
        if (admin == null || !admin.isAdmin()) return;

        EditText etReason = new EditText(requireContext());
        etReason.setHint("Unesite obavezan razlog odbijanja...");
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        etReason.setPadding(pad, pad, pad, pad);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Odbij prijavu")
                .setMessage("Za odbijanje prijave obavezno je navesti razlog odbijenice.")
                .setView(etReason)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Odbij prijavu", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button btnOk = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            btnOk.setOnClickListener(v -> {
                String reason = etReason.getText().toString().trim();
                if (TextUtils.isEmpty(reason)) {
                    Toast.makeText(requireContext(), "Razlog odbijanja je obavezan!", Toast.LENGTH_SHORT).show();
                    return;
                }
                reportRepository.rejectReport(requireContext(), report, admin.getUid(), reason,
                        new ResultCallback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                if (!isAdded()) return;
                                dialog.dismiss();
                                Toast.makeText(requireContext(),
                                        "Prijava je odbijena i korisnik je obavešten.",
                                        Toast.LENGTH_LONG).show();
                                loadAllReports();
                            }

                            @Override
                            public void onError(String message) {
                                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                            }
                        });
            });
        });

        dialog.show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private static class AdminReportsAdapter extends RecyclerView.Adapter<AdminReportsAdapter.VH> {
        interface Listener {
            void onInspect(ContentReport report);
            void onAccept(ContentReport report);
            void onReject(ContentReport report);
        }

        private final List<ContentReport> items = new ArrayList<>();
        private final Listener listener;
        private final SimpleDateFormat df = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());

        AdminReportsAdapter(Listener listener) {
            this.listener = listener;
        }

        void submitList(List<ContentReport> list) {
            items.clear();
            if (list != null) items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemReportCardBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            ContentReport r = items.get(position);
            ItemReportCardBinding b = holder.binding;

            b.tvReportHeader.setText(ReportRepository.targetLabel(r.getTargetType()).toUpperCase(Locale.getDefault()));
            b.tvReportMeta.setText("Prijavio: @" + r.getReporterUsername() + " • " + df.format(new Date(r.getCreatedAt())));
            b.tvReportPreview.setText(r.getTargetPreviewText() != null ? r.getTargetPreviewText() : "");
            b.tvReportReason.setText("Razlog: " + (r.getReason() != null ? r.getReason() : ""));

            if (!TextUtils.isEmpty(r.getTargetImageUrl())) {
                b.ivReportPhoto.setVisibility(View.VISIBLE);
                ImageUtils.loadImage(b.ivReportPhoto, r.getTargetImageUrl(), R.drawable.ic_recipe_placeholder);
            } else {
                b.ivReportPhoto.setVisibility(View.GONE);
            }

            b.tvReportStatus.setText(ReportRepository.statusLabel(r.getStatus()));
            boolean isNew = ContentReport.STATUS_NEW.equals(r.getStatus());
            if (isNew) {
                b.tvReportStatus.setBackgroundColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.status_warning_bg));
                b.tvReportStatus.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.status_warning_text));
            } else if (ContentReport.STATUS_ACCEPTED.equals(r.getStatus())) {
                b.tvReportStatus.setBackgroundColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.status_ready_bg));
                b.tvReportStatus.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.status_ready_text));
            } else {
                b.tvReportStatus.setBackgroundColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.allergen_chip_bg));
                b.tvReportStatus.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.allergen_chip_text));
            }

            if (ContentReport.STATUS_REJECTED.equals(r.getStatus()) && !TextUtils.isEmpty(r.getAdminRejectionReason())) {
                b.tvRejectionReason.setVisibility(View.VISIBLE);
                b.tvRejectionReason.setText("Razlog odbijanja: " + r.getAdminRejectionReason());
            } else {
                b.tvRejectionReason.setVisibility(View.GONE);
            }

            b.btnInspectTarget.setVisibility(!TextUtils.isEmpty(r.getRecipeId()) ? View.VISIBLE : View.GONE);
            b.btnInspectTarget.setOnClickListener(v -> listener.onInspect(r));

            b.btnAcceptReport.setVisibility(isNew ? View.VISIBLE : View.GONE);
            b.btnRejectReport.setVisibility(isNew ? View.VISIBLE : View.GONE);
            b.btnAcceptReport.setOnClickListener(v -> listener.onAccept(r));
            b.btnRejectReport.setOnClickListener(v -> listener.onReject(r));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final ItemReportCardBinding binding;

            VH(ItemReportCardBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }
}
