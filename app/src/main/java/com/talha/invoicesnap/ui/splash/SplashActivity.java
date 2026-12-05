package com.talha.invoicesnap.ui.splash;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.talha.invoicesnap.databinding.ActivitySplashBinding;
import com.talha.invoicesnap.ui.auth.LoginActivity;
import com.talha.invoicesnap.ui.main.MainActivity;
import com.talha.invoicesnap.ui.onboarding.OnboardingActivity;
import com.talha.invoicesnap.util.PrefsManager;

public class SplashActivity extends AppCompatActivity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable go = this::route;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(ActivitySplashBinding.inflate(getLayoutInflater()).getRoot());
        handler.postDelayed(go, 1200);
    }

    private void route() {
        Intent next;
        if (!new PrefsManager(this).isOnboardingDone()) {
            next = new Intent(this, OnboardingActivity.class);
        } else if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            next = new Intent(this, LoginActivity.class);
        } else {
            next = new Intent(this, MainActivity.class);
        }
        startActivity(next);
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(go);
        super.onDestroy();
    }
}
