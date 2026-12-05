package com.talha.invoicesnap.ui.auth;

import android.content.Context;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.talha.invoicesnap.R;

/** Turns Firebase Auth exceptions into messages a normal user can understand. */
final class AuthErrors {

    private AuthErrors() {
    }

    static String message(Context c, Exception e) {
        if (e instanceof FirebaseNetworkException) {
            return c.getString(R.string.err_network);
        }
        if (e instanceof FirebaseAuthWeakPasswordException) {
            return c.getString(R.string.err_weak_password);
        }
        if (e instanceof FirebaseAuthUserCollisionException) {
            return c.getString(R.string.err_email_in_use);
        }
        if (e instanceof FirebaseAuthInvalidUserException
                || e instanceof FirebaseAuthInvalidCredentialsException) {
            return c.getString(R.string.err_bad_credentials);
        }
        if (e instanceof FirebaseAuthException
                && "ERROR_TOO_MANY_REQUESTS".equals(((FirebaseAuthException) e).getErrorCode())) {
            return c.getString(R.string.err_too_many);
        }
        return c.getString(R.string.err_generic);
    }
}
