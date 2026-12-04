package com.talha.invoicesnap;

import android.app.Application;

import com.talha.invoicesnap.insights.InsightsWorker;
import com.talha.invoicesnap.insights.NotificationHelper;
import com.talha.invoicesnap.util.PrefsManager;
import com.talha.invoicesnap.util.SyncScheduler;

public class InvoiceSnapApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        new PrefsManager(this).applyTheme();
        SyncScheduler.schedulePeriodic(this);
        NotificationHelper.ensureChannel(this);
        InsightsWorker.schedulePeriodic(this);
        com.talha.invoicesnap.data.RecurringWorker.schedulePeriodic(this);
    }
}
