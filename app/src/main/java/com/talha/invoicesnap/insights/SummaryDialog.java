package com.talha.invoicesnap.insights;

import android.app.Activity;
import android.content.Intent;
import android.view.View;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.databinding.DialogSummaryBinding;

/** Shows the AI monthly summary with a progress spinner and a Share button. */
public final class SummaryDialog {

    private SummaryDialog() {
    }

    public static void show(Activity activity) {
        DialogSummaryBinding vb = DialogSummaryBinding.inflate(activity.getLayoutInflater());
        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.summary_title)
                .setView(vb.getRoot())
                .setPositiveButton(R.string.close, null)
                .create();
        dialog.show();
        vb.btnShare.setVisibility(View.GONE);
        SummaryService.generate(activity, (text, fromAi) -> {
            if (activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()) {
                return;
            }
            vb.progress.setVisibility(View.GONE);
            vb.tvSummary.setText(text);
            vb.tvSource.setText(fromAi ? R.string.summary_ai : R.string.summary_basic);
            vb.btnShare.setVisibility(View.VISIBLE);
            vb.btnShare.setOnClickListener(v -> {
                Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, text);
                activity.startActivity(Intent.createChooser(send, activity.getString(R.string.action_share)));
            });
        });
    }
}
