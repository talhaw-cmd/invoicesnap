package com.talha.invoicesnap.util;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.talha.invoicesnap.data.AppRepository;

import java.util.concurrent.TimeUnit;

/** Schedules background pushes of unsynced invoices to Firestore (only when online). */
public final class SyncScheduler {

    private SyncScheduler() {
    }

    private static Constraints online() {
        return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
    }

    public static void syncNow(Context context) {
        OneTimeWorkRequest req = new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setConstraints(online())
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(
                "sync_now", ExistingWorkPolicy.APPEND_OR_REPLACE, req);
    }

    public static void schedulePeriodic(Context context) {
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(SyncWorker.class, 6, TimeUnit.HOURS)
                .setConstraints(online())
                .build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "sync_periodic", ExistingPeriodicWorkPolicy.KEEP, req);
    }

    public static class SyncWorker extends Worker {

        public SyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
            super(context, params);
        }

        @NonNull
        @Override
        public Result doWork() {
            int n = AppRepository.get(getApplicationContext()).syncPendingBlocking();
            return n >= 0 ? Result.success() : Result.retry();
        }
    }
}
