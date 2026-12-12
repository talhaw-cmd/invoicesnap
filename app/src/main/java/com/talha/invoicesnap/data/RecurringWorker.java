package com.talha.invoicesnap.data;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.firebase.auth.FirebaseAuth;

import java.util.concurrent.TimeUnit;

/** Creates this month's invoices for recurring expenses (rent, internet...) once a day. */
public class RecurringWorker extends Worker {

    public RecurringWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    public static void schedulePeriodic(Context context) {
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(RecurringWorker.class, 24, TimeUnit.HOURS).build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "recurring_daily", ExistingPeriodicWorkPolicy.KEEP, req);
    }

    public static void runNow(Context context) {
        OneTimeWorkRequest req = new OneTimeWorkRequest.Builder(RecurringWorker.class).build();
        WorkManager.getInstance(context).enqueueUniqueWork("recurring_now", ExistingWorkPolicy.KEEP, req);
    }

    @NonNull
    @Override
    public Result doWork() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            return Result.success();
        }
        try {
            BizRepository.get(getApplicationContext()).runRecurringBlocking();
            return Result.success();
        } catch (RuntimeException e) {
            return Result.retry();
        }
    }
}
