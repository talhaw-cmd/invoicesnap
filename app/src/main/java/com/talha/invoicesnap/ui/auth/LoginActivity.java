package com.talha.invoicesnap.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.data.AppRepository;
import com.talha.invoicesnap.databinding.ActivityLoginBinding;
import com.talha.invoicesnap.ui.main.MainActivity;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding b;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        b.btnLogin.setOnClickListener(v -> attemptLogin());
        b.btnSignup.setOnClickListener(v -> startActivity(new Intent(this, SignupActivity.class)));
        b.btnForgot.setOnClickListener(v -> startActivity(new Intent(this, ForgotPasswordActivity.class)));
    }

    private void attemptLogin() {
        String email = text(b.etEmail.getText());
        String password = b.etPassword.getText() == null ? "" : b.etPassword.getText().toString();
        b.tilEmail.setError(null);
        b.tilPassword.setError(null);

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            b.tilEmail.setError(getString(R.string.err_email_invalid));
            return;
        }
        if (password.isEmpty()) {
            b.tilPassword.setError(getString(R.string.err_password_required));
            return;
        }

        setBusy(true);
        FirebaseAuth.getInstance().signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(r -> {
                    // Bring this account's invoices back from the cloud in the background.
                    AppRepository.get(this).restoreFromCloud(null);
                    startActivity(new Intent(this, MainActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                    finish();
                })
                .addOnFailureListener(e -> {
                    setBusy(false);
                    Snackbar.make(b.getRoot(), AuthErrors.message(this, e), Snackbar.LENGTH_LONG).show();
                });
    }

    private void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        b.btnLogin.setEnabled(!busy);
        b.btnSignup.setEnabled(!busy);
        b.btnForgot.setEnabled(!busy);
    }

    private static String text(CharSequence cs) {
        return cs == null ? "" : cs.toString().trim();
    }
}
