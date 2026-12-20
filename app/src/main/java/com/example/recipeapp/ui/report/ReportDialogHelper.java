package com.example.recipeapp.ui.report;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.example.recipeapp.R;
import com.example.recipeapp.core.util.ResultCallback;
import com.example.recipeapp.data.repository.ReportRepository;
import com.example.recipeapp.domain.model.ContentReport;
import com.example.recipeapp.domain.model.User;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

/**
 * Zajednički dijalog za prijavljivanje recepta, komentara ili fotografije (tačka 9).
 */
public final class ReportDialogHelper {
    private ReportDialogHelper() {
    }

    public static void show(
            Context context,
            @Nullable User currentUser,
            String targetType,
            String targetId,
            String recipeId,
            String previewText,
            @Nullable String imageUrl
    ) {
        if (currentUser == null) {
            Toast.makeText(context, "Prijavite se da biste prijavili sadržaj.", Toast.LENGTH_SHORT).show();
            return;
        }

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_report_content, null);
        TextView tvPreview = view.findViewById(R.id.tvReportTargetPreview);
        RadioGroup rg = view.findViewById(R.id.rgReportReasons);
        TextInputEditText etDetails = view.findViewById(R.id.etReportReasonDetails);

        tvPreview.setText("Prijavljujete " + ReportRepository.targetLabel(targetType) + ": " + previewText);

        new MaterialAlertDialogBuilder(context)
                .setTitle("Prijavi neprikladan sadržaj")
                .setView(view)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton("Pošalji prijavu", (d, w) -> {
                    int checkedId = rg.getCheckedRadioButtonId();
                    RadioButton rb = view.findViewById(checkedId);
                    String baseReason = rb != null ? rb.getText().toString() : "Neprikladan sadržaj";
                    String extra = etDetails.getText() != null ? etDetails.getText().toString().trim() : "";
                    String finalReason = TextUtils.isEmpty(extra) ? baseReason : (baseReason + " — " + extra);

                    ContentReport report = new ContentReport();
                    report.setTargetType(targetType);
                    report.setTargetId(targetId);
                    report.setRecipeId(recipeId);
                    report.setTargetPreviewText(previewText);
                    report.setTargetImageUrl(imageUrl);
                    report.setReporterId(currentUser.getUid());
                    report.setReporterUsername(currentUser.getUsername());
                    report.setReason(finalReason);

                    new ReportRepository().submitReport(report, new ResultCallback<ContentReport>() {
                        @Override
                        public void onSuccess(ContentReport data) {
                            Toast.makeText(context,
                                    "Prijava je poslata administratoru. Status možete pratiti na profilu pod \"Moje prijave\".",
                                    Toast.LENGTH_LONG).show();
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }
}
