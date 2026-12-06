package com.talha.invoicesnap.ui.main;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.os.Bundle;
import android.view.View;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.databinding.ActivityMainBinding;
import com.talha.invoicesnap.receivers.NetworkChangeReceiver;
import com.talha.invoicesnap.ui.auth.LoginActivity;
import com.talha.invoicesnap.ui.scan.ScanActivity;
import com.talha.invoicesnap.insights.SummaryDialog;
import com.talha.invoicesnap.util.NetworkUtil;
import com.talha.invoicesnap.util.PrefsManager;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding b;
    private NetworkChangeReceiver networkReceiver;

    /** Intent extra set by the "monthly summary ready" notification. */
    public static final String EXTRA_OPEN_SUMMARY = "open_summary";

    private final ActivityResultLauncher<String> notifPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            startActivity(new Intent(this, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
            return;
        }
        b = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        com.talha.invoicesnap.data.BizRepository.get(this).backfillOnce();
        com.talha.invoicesnap.data.RecurringWorker.runNow(this);

        b.bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            Fragment f;
            if (id == R.id.nav_home) {
                f = new HomeFragment();
            } else if (id == R.id.nav_invoices) {
                f = new InvoicesFragment();
            } else if (id == R.id.nav_inventory) {
                f = new com.talha.invoicesnap.ui.inventory.InventoryFragment();
            } else if (id == R.id.nav_reports) {
                f = new ReportsFragment();
            } else {
                f = new SettingsFragment();
            }
            getSupportFragmentManager().beginTransaction().replace(R.id.container, f).commit();
            return true;
        });
        if (savedInstanceState == null) {
            b.bottomNav.setSelectedItemId(R.id.nav_home);
        }

        b.fabScan.setOnClickListener(v -> startActivity(new Intent(this, ScanActivity.class)));

        askNotificationPermissionOnce();
        handleIntent(getIntent());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (b.bottomNav.getSelectedItemId() != R.id.nav_home) {
                    b.bottomNav.setSelectedItemId(R.id.nav_home);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (b != null) {
            handleIntent(intent);
        }
    }

    private void handleIntent(Intent intent) {
        if (intent != null && intent.getBooleanExtra(EXTRA_OPEN_SUMMARY, false)) {
            intent.removeExtra(EXTRA_OPEN_SUMMARY);
            SummaryDialog.show(this);
        }
    }

    /** Android 13+ needs a runtime permission for notifications; ask once, only if alerts are on. */
    private void askNotificationPermissionOnce() {
        PrefsManager prefs = new PrefsManager(this);
        if (Build.VERSION.SDK_INT >= 33 && prefs.isSmartAlerts() && !prefs.isNotifPermAsked()
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            prefs.setNotifPermAsked(true);
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (b == null) {
            return;
        }
        // BroadcastReceiver: react when the internet goes away or comes back.
        showOffline(!NetworkUtil.isOnline(this));
        networkReceiver = new NetworkChangeReceiver(online -> showOffline(!online));
        ContextCompat.registerReceiver(this, networkReceiver,
                new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION),
                ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    @Override
    protected void onStop() {
        if (networkReceiver != null) {
            unregisterReceiver(networkReceiver);
            networkReceiver = null;
        }
        super.onStop();
    }

    private void showOffline(boolean offline) {
        b.tvOffline.setVisibility(offline ? View.VISIBLE : View.GONE);
    }

    /** Lets fragments jump to another tab (e.g. "See all" on the home screen). */
    public void selectTab(int menuId) {
        b.bottomNav.setSelectedItemId(menuId);
    }
}
