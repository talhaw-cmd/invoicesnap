package com.talha.invoicesnap.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.talha.invoicesnap.util.SyncScheduler;

/**
 * Manifest-declared BroadcastReceiver. After the phone restarts or the app is updated it
 * schedules the periodic background sync again, so waiting invoices are never forgotten.
 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            SyncScheduler.schedulePeriodic(context);
        }
    }
}
