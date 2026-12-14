package com.talha.invoicesnap.ui.smart;

import android.app.Activity;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.smart.ReminderDrafter;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Shows an editable payment reminder in the chosen language and lets the user share it (WhatsApp, SMS...). */
public final class ReminderDialog {

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    private ReminderDialog() {
    }

    public static void show(Activity activity, ReminderDrafter.Facts facts) {
        View v = LayoutInflater.from(activity).inflate(R.layout.dialog_reminder, null);
        ChipGroup group = v.findViewById(R.id.langGroup);
        EditText et = v.findViewById(R.id.etMessage);
        LinearProgressIndicator progress = v.findViewById(R.id.remindProgress);
        final int[] request = {0};

        Runnable load = () -> {
            int mine = ++request[0];
            String lang = group.getCheckedChipId() == R.id.chipUrdu ? ReminderDrafter.URDU
                    : group.getCheckedChipId() == R.id.chipEn ? ReminderDrafter.EN : ReminderDrafter.ROMAN;
            progress.setVisibility(View.VISIBLE);
            IO.execute(() -> {
                String text = ReminderDrafter.draft(activity.getApplicationContext(), facts, lang);
                activity.runOnUiThread(() -> {
                    if (mine != request[0] || activity.isFinishing() || activity.isDestroyed()) {
                        return;
                    }
                    progress.setVisibility(View.GONE);
                    et.setText(text);
                });
            });
        };
        group.setOnCheckedStateChangeListener((g, ids) -> load.run());
        load.run();

        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.reminder_title)
                .setView(v)
                .setPositiveButton(R.string.reminder_share, (d, w) -> share(activity, et.getText().toString()))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    public static void share(Activity activity, String text) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, text);
        activity.startActivity(Intent.createChooser(send, null));
    }
}
