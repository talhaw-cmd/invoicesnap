package com.talha.invoicesnap.ui.main;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.databinding.FragmentSettingsBinding;
import com.talha.invoicesnap.ui.accuracy.AccuracyActivity;
import com.talha.invoicesnap.ui.auth.LoginActivity;
import com.talha.invoicesnap.insights.NotificationHelper;
import com.talha.invoicesnap.ui.budgets.BudgetsActivity;
import com.talha.invoicesnap.ui.categories.CategoriesActivity;
import com.talha.invoicesnap.ui.vendors.VendorsActivity;
import com.talha.invoicesnap.util.PrefsManager;

public class SettingsFragment extends Fragment {

    private static final int[] THEME_MODES = {
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            AppCompatDelegate.MODE_NIGHT_NO,
            AppCompatDelegate.MODE_NIGHT_YES};

    private FragmentSettingsBinding b;
    private PrefsManager prefs;

    private final ActivityResultLauncher<String> notifPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted) {
                    Toast.makeText(requireContext(), R.string.notif_blocked, Toast.LENGTH_LONG).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = FragmentSettingsBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        prefs = new PrefsManager(requireContext());

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String name = user == null || user.getDisplayName() == null || user.getDisplayName().isEmpty()
                ? getString(R.string.app_name) : user.getDisplayName();
        b.tvName.setText(name);
        b.tvEmail.setText(user == null || user.getEmail() == null ? "" : user.getEmail());
        b.tvAvatar.setText(name.substring(0, 1).toUpperCase());
        b.tvVersion.setText(getString(R.string.version_fmt, versionName()));

        refreshValues();
        b.switchGemini.setChecked(prefs.isUseGemini());
        b.switchAlerts.setChecked(prefs.isSmartAlerts());
        b.rowAlerts.setOnClickListener(v -> {
            boolean now = !prefs.isSmartAlerts();
            prefs.setSmartAlerts(now);
            b.switchAlerts.setChecked(now);
            if (now && !NotificationHelper.canNotify(requireContext())) {
                if (android.os.Build.VERSION.SDK_INT >= 33) {
                    notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
                } else {
                    Toast.makeText(requireContext(), R.string.notif_blocked, Toast.LENGTH_LONG).show();
                }
            }
        });
        b.rowCustomers.setOnClickListener(v -> startActivity(new Intent(requireContext(), com.talha.invoicesnap.ui.parties.PartiesActivity.class)
                .putExtra(com.talha.invoicesnap.ui.parties.PartiesActivity.EXTRA_TYPE, com.talha.invoicesnap.data.Party.CUSTOMER)));
        b.rowSuppliers.setOnClickListener(v -> startActivity(new Intent(requireContext(), com.talha.invoicesnap.ui.parties.PartiesActivity.class)
                .putExtra(com.talha.invoicesnap.ui.parties.PartiesActivity.EXTRA_TYPE, com.talha.invoicesnap.data.Party.SUPPLIER)));
        b.rowBizProfile.setOnClickListener(v -> startActivity(new Intent(requireContext(), com.talha.invoicesnap.ui.business.BusinessProfileActivity.class)));
        b.rowRecurring.setOnClickListener(v -> startActivity(new Intent(requireContext(), com.talha.invoicesnap.ui.business.RecurringActivity.class)));
        b.rowActivity.setOnClickListener(v -> startActivity(new Intent(requireContext(), com.talha.invoicesnap.ui.business.ActivityLogActivity.class)));
        b.rowReports.setOnClickListener(v -> startActivity(new Intent(requireContext(), com.talha.invoicesnap.ui.business.BusinessReportsActivity.class)));
        b.rowBudgets.setOnClickListener(v -> startActivity(new Intent(requireContext(), BudgetsActivity.class)));

        b.rowTheme.setOnClickListener(v -> pickTheme());
        b.rowCurrency.setOnClickListener(v -> pickCurrency());
        b.rowGemini.setOnClickListener(v -> {
            boolean now = !prefs.isUseGemini();
            prefs.setUseGemini(now);
            b.switchGemini.setChecked(now);
        });
        b.rowCategories.setOnClickListener(v -> startActivity(new Intent(requireContext(), CategoriesActivity.class)));
        b.rowVendors.setOnClickListener(v -> startActivity(new Intent(requireContext(), VendorsActivity.class)));
        b.rowAccuracy.setOnClickListener(v -> startActivity(new Intent(requireContext(), AccuracyActivity.class)));
        b.rowSync.setOnClickListener(v -> syncNow());
        b.rowRestore.setOnClickListener(v -> restore());
        b.rowLogout.setOnClickListener(v -> confirmLogout());
    }

    private void refreshValues() {
        String[] themes = getResources().getStringArray(R.array.theme_options);
        int mode = prefs.getThemeMode();
        int idx = 0;
        for (int i = 0; i < THEME_MODES.length; i++) {
            if (THEME_MODES[i] == mode) {
                idx = i;
            }
        }
        b.tvThemeValue.setText(themes[idx]);
        b.tvCurrencyValue.setText(prefs.getCurrency());
    }

    private void pickTheme() {
        String[] themes = getResources().getStringArray(R.array.theme_options);
        int current = 0;
        for (int i = 0; i < THEME_MODES.length; i++) {
            if (THEME_MODES[i] == prefs.getThemeMode()) {
                current = i;
            }
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.theme)
                .setSingleChoiceItems(themes, current, (d, which) -> {
                    prefs.setThemeMode(THEME_MODES[which]);
                    d.dismiss();
                })
                .show();
    }

    private void pickCurrency() {
        String[] list = PrefsManager.CURRENCIES;
        int current = 0;
        for (int i = 0; i < list.length; i++) {
            if (list[i].equals(prefs.getCurrency())) {
                current = i;
            }
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.default_currency)
                .setSingleChoiceItems(list, current, (d, which) -> {
                    prefs.setCurrency(list[which]);
                    refreshValues();
                    d.dismiss();
                })
                .show();
    }

    private void syncNow() {
        Snackbar.make(b.getRoot(), R.string.syncing, Snackbar.LENGTH_SHORT).show();
        AppRepository.get(requireContext()).syncNowAsync(n -> {
            if (b == null) {
                return;
            }
            String msg = n == null || n < 0 ? getString(R.string.sync_failed)
                    : getResources().getQuantityString(R.plurals.synced_count, n, n);
            Snackbar.make(b.getRoot(), msg, Snackbar.LENGTH_LONG).show();
        });
    }

    private void restore() {
        Snackbar.make(b.getRoot(), R.string.restoring, Snackbar.LENGTH_SHORT).show();
        AppRepository.get(requireContext()).restoreFromCloud(n -> {
            if (b == null) {
                return;
            }
            String msg = n == null || n < 0 ? getString(R.string.restore_failed)
                    : getResources().getQuantityString(R.plurals.restored_count, n, n);
            Snackbar.make(b.getRoot(), msg, Snackbar.LENGTH_LONG).show();
        });
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.logout)
                .setMessage(R.string.logout_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.logout, (d, w) -> {
                    FirebaseAuth.getInstance().signOut();
                    startActivity(new Intent(requireContext(), LoginActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                })
                .show();
    }

    private String versionName() {
        try {
            return requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "1.0";
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
