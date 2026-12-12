package com.talha.invoicesnap.insights;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.AppDatabase;
import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.util.DateUtil;
import com.talha.invoicesnap.util.PrefsManager;

import java.util.List;
import java.util.concurrent.TimeUnit;

/** Runs the smart-alert rules once a day (and after each saved invoice) and posts new findings. */
public class InsightsWorker extends Worker {

    private static final int MAX_PER_RUN = 3;

    public InsightsWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    public static void schedulePeriodic(Context context) {
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(InsightsWorker.class, 24, TimeUnit.HOURS).build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "insights_daily", ExistingPeriodicWorkPolicy.KEEP, req);
    }

    public static void runNow(Context context) {
        OneTimeWorkRequest req = new OneTimeWorkRequest.Builder(InsightsWorker.class).build();
        WorkManager.getInstance(context).enqueueUniqueWork("insights_now", ExistingWorkPolicy.REPLACE, req);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context ctx = getApplicationContext();
        PrefsManager prefs = new PrefsManager(ctx);
        if (!prefs.isSmartAlerts()) {
            return Result.success();
        }
        int posted = 0;
        List<Insight> list = InsightsLoader.load(ctx);
        for (Insight i : list) {
            if (posted >= MAX_PER_RUN) {
                break;
            }
            if (prefs.wasNotified(i.key)) {
                continue;
            }
            // Mark first: if notifications are blocked we still do not retry the same finding forever.
            prefs.markNotified(i.key);
            NotificationHelper.post(ctx, Math.abs(i.key.hashCode()), i.title, i.detail, false);
            posted++;
        }
        // Days 1-5: remind once per month that last month's AI summary is ready.
        if (DateUtil.dayOfMonth() <= 5) {
            String key = "summary:" + DateUtil.monthTag(0);
            if (!prefs.wasNotified(key)) {
                long[] lm = DateUtil.monthBounds(1);
                String uid = AppRepository.get(ctx).uid();
                if (AppDatabase.get(ctx).invoiceDao().countSync(uid, lm[0], lm[1]) > 0) {
                    prefs.markNotified(key);
                    NotificationHelper.post(ctx, Math.abs(key.hashCode()),
                            ctx.getString(R.string.notif_summary_title),
                            ctx.getString(R.string.notif_summary_text, DateUtil.monthLabel(1)), true);
                }
            }
        }
        return Result.success();
    }
}
