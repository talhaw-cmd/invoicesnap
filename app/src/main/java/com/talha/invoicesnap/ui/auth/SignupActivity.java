package com.talha.invoicesnap.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.talha.invoicesnap.R;
import com.talha.invoicesnap.databinding.ActivitySignupBinding;
import com.talha.invoicesnap.ui.main.MainActivity;

public class SignupActivity extends AppCompatActivity {

    private ActivitySignupBinding b;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivitySignupBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        b.btnCreate.setOnClickListener(v -> attemptSignup());
        b.btnBack.setOnClickListener(v -> finish());
    }

    private void attemptSignup() {
        String name = text(b.etName.getText());
        String email = text(b.etEmail.getText());
        String password = b.etPassword.getText() == null ? "" : b.etPassword.getText().toString();
        String confirm = b.etConfirm.getText() == null ? "" : b.etConfirm.getText().toString();
        b.tilName.setError(null);
        b.tilEmail.setError(null);
        b.tilPassword.setError(null);
        b.tilConfirm.setError(null);

        if (name.isEmpty()) {
            b.tilName.setError(getString(R.string.err_name_required));
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            b.tilEmail.setError(getString(R.string.err_email_invalid));
            return;
        }
        if (password.length() < 6) {
            b.tilPassword.setError(getString(R.string.err_weak_password));
            return;
        }
        if (!password.equals(confirm)) {
            b.tilConfirm.setError(getString(R.string.err_password_mismatch));
            return;
        }

        setBusy(true);
        FirebaseAuth auth = FirebaseAuth.getInstance();
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();
                    if (user != null) {
                        user.updateProfile(new UserProfileChangeRequest.Builder().setDisplayName(name).build())
                                .addOnCompleteListener(t -> goMain());
                    } else {
                        goMain();
                    }
                })
                .addOnFailureListener(e -> {
                    setBusy(false);
                    Snackbar.make(b.getRoot(), AuthErrors.message(this, e), Snackbar.LENGTH_LONG).show();
                });
    }

    private void goMain() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    private void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        b.btnCreate.setEnabled(!busy);
        b.btnBack.setEnabled(!busy);
    }

    private static String text(CharSequence cs) {
        return cs == null ? "" : cs.toString().trim();
    }
}
