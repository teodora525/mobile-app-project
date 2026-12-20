package com.example.recipeapp.ui.report;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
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
 * Pregled sopstvenih prijava korisnika sa mogućnošću povlačenja dok su u statusu "nova" (tačka 9).
 */
public class MyReportsFragment extends Fragment {
    private FragmentReportsListBinding binding;
    private SessionViewModel sessionViewModel;
    private final ReportRepository reportRepository = new ReportRepository();
    private UserReportsAdapter adapter;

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

        binding.rvReports.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new UserReportsAdapter(this::confirmWithdraw, this::openRecipe);
        binding.rvReports.setAdapter(adapter);

        binding.swipeRefresh.setOnRefreshListener(this::loadMyReports);
        loadMyReports();
    }

    private void loadMyReports() {
        User current = sessionViewModel.getCurrentUser().getValue();
        if (current == null) {
            binding.swipeRefresh.setRefreshing(false);
            binding.tvReportsEmpty.setVisibility(View.VISIBLE);
            binding.tvReportsEmpty.setText("Prijavite se da biste videli svoje prijave.");
            return;
        }
        binding.swipeRefresh.setRefreshing(true);
        reportRepository.getReportsByUser(current.getUid(), new ResultCallback<List<ContentReport>>() {
            @Override
            public void onSuccess(List<ContentReport> data) {
                if (!isAdded() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                adapter.submitList(data);
                binding.tvReportsEmpty.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) return;
                binding.swipeRefresh.setRefreshing(false);
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void confirmWithdraw(ContentReport report) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Povlačenje prijave")
                .setMessage("Da li ste sigurni da želite da povučete ovu prijavu?")
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Povuci", (d, w) ->
                        reportRepository.withdrawReport(report, new ResultCallback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(), "Prijava je povučena.", Toast.LENGTH_SHORT).show();
                                loadMyReports();
                            }

                            @Override
                            public void onError(String message) {
                                if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                            }
                        }))
                .show();
    }

    private void openRecipe(ContentReport report) {
        if (TextUtils.isEmpty(report.getRecipeId()) || binding == null) return;
        Bundle args = new Bundle();
        args.putString("recipeId", report.getRecipeId());
        Navigation.findNavController(binding.getRoot()).navigate(R.id.recipeDetailFragment, args);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private interface OnReportClick {
        void onClick(ContentReport report);
    }

    private static class UserReportsAdapter extends RecyclerView.Adapter<UserReportsAdapter.VH> {
        private final List<ContentReport> items = new ArrayList<>();
        private final OnReportClick onWithdraw;
        private final OnReportClick onOpen;
        private final SimpleDateFormat df = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());

        UserReportsAdapter(OnReportClick onWithdraw, OnReportClick onOpen) {
            this.onWithdraw = onWithdraw;
            this.onOpen = onOpen;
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

            b.tvReportHeader.setText("Prijava: " + ReportRepository.targetLabel(r.getTargetType()).toUpperCase(Locale.getDefault()));
            b.tvReportMeta.setText("Datum: " + df.format(new Date(r.getCreatedAt())));
            b.tvReportPreview.setText(r.getTargetPreviewText() != null ? r.getTargetPreviewText() : "");
            b.tvReportReason.setText("Razlog: " + (r.getReason() != null ? r.getReason() : ""));

            if (!TextUtils.isEmpty(r.getTargetImageUrl())) {
                b.ivReportPhoto.setVisibility(View.VISIBLE);
                ImageUtils.loadImage(b.ivReportPhoto, r.getTargetImageUrl(), R.drawable.ic_recipe_placeholder);
            } else {
                b.ivReportPhoto.setVisibility(View.GONE);
            }

            b.tvReportStatus.setText(ReportRepository.statusLabel(r.getStatus()));
            if (ContentReport.STATUS_NEW.equals(r.getStatus())) {
                b.tvReportStatus.setBackgroundColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.status_warning_bg));
                b.tvReportStatus.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.status_warning_text));
                b.btnWithdrawReport.setVisibility(View.VISIBLE);
                b.btnWithdrawReport.setOnClickListener(v -> onWithdraw.onClick(r));
            } else if (ContentReport.STATUS_ACCEPTED.equals(r.getStatus())) {
                b.tvReportStatus.setBackgroundColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.status_ready_bg));
                b.tvReportStatus.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.status_ready_text));
                b.btnWithdrawReport.setVisibility(View.GONE);
            } else {
                b.tvReportStatus.setBackgroundColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.allergen_chip_bg));
                b.tvReportStatus.setTextColor(ContextCompat.getColor(b.getRoot().getContext(), R.color.allergen_chip_text));
                b.btnWithdrawReport.setVisibility(View.GONE);
            }

            if (ContentReport.STATUS_REJECTED.equals(r.getStatus()) && !TextUtils.isEmpty(r.getAdminRejectionReason())) {
                b.tvRejectionReason.setVisibility(View.VISIBLE);
                b.tvRejectionReason.setText("Razlog odbijanja: " + r.getAdminRejectionReason());
            } else {
                b.tvRejectionReason.setVisibility(View.GONE);
            }

            if (!TextUtils.isEmpty(r.getRecipeId())) {
                b.btnInspectTarget.setVisibility(View.VISIBLE);
                b.btnInspectTarget.setOnClickListener(v -> onOpen.onClick(r));
            } else {
                b.btnInspectTarget.setVisibility(View.GONE);
            }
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
