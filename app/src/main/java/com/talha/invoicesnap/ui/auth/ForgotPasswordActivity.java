package com.talha.invoicesnap.ui.auth;

import android.os.Bundle;
import android.util.Patterns;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.databinding.ActivityForgotPasswordBinding;

public class ForgotPasswordActivity extends AppCompatActivity {

    private ActivityForgotPasswordBinding b;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityForgotPasswordBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        b.btnBack.setOnClickListener(v -> finish());
        b.btnSend.setOnClickListener(v -> {
            String email = b.etEmail.getText() == null ? "" : b.etEmail.getText().toString().trim();
            b.tilEmail.setError(null);
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                b.tilEmail.setError(getString(R.string.err_email_invalid));
                return;
            }
            setBusy(true);
            FirebaseAuth.getInstance().sendPasswordResetEmail(email)
                    .addOnSuccessListener(x -> {
                        setBusy(false);
                        Snackbar.make(b.getRoot(), R.string.reset_sent, Snackbar.LENGTH_LONG).show();
                    })
                    .addOnFailureListener(e -> {
                        setBusy(false);
                        Snackbar.make(b.getRoot(), AuthErrors.message(this, e), Snackbar.LENGTH_LONG).show();
                    });
        });
    }

    private void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        b.btnSend.setEnabled(!busy);
    }
}
