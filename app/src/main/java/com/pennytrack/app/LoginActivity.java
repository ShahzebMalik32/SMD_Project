package com.pennytrack.app;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;

public class LoginActivity extends AppCompatActivity {
    private EditText etEmail, etPassword;
    private Button btnLogin;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            if (FirebaseAuth.getInstance().getCurrentUser() != null) { openMain(); return; }
        } catch (Exception e) {
            if (Repo.get(this).hasProfile()) { openMain(); return; }
        }
        setContentView(R.layout.activity_login);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnLogin.setOnClickListener(v -> login());
        ((TextView) findViewById(R.id.tvForgot)).setOnClickListener(v -> reset());
        findViewById(R.id.tvRegister).setOnClickListener(v -> startActivity(new Intent(this, RegisterActivity.class)));
    }

    private boolean emailOk() {
        String e = etEmail.getText().toString().trim();
        if (!Patterns.EMAIL_ADDRESS.matcher(e).matches()) { etEmail.setError("Enter a valid email"); return false; }
        return true;
    }

    private void login() {
        if (!emailOk()) return;
        String pw = etPassword.getText().toString();
        if (pw.isEmpty()) { etPassword.setError("Enter your password"); return; }
        btnLogin.setEnabled(false);
        btnLogin.setText("Signing in...");

        final Runnable doLocalLogin = () -> Repo.get(this).pull(this::openMain);

        try {
            FirebaseAuth.getInstance().signInWithEmailAndPassword(etEmail.getText().toString().trim(), pw)
                    .addOnSuccessListener(r -> Repo.get(this).pull(this::openMain))
                    .addOnFailureListener(e -> {
                        if (e.getMessage() != null && e.getMessage().contains("not initialized")) {
                            doLocalLogin.run();
                        } else {
                            btnLogin.setEnabled(true);
                            btnLogin.setText("Log in");
                            Toast.makeText(this, "Login failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
        } catch (Exception ex) {
            doLocalLogin.run();
        }
    }

    private void reset() {
        if (!emailOk()) return;
        try {
            FirebaseAuth.getInstance().sendPasswordResetEmail(etEmail.getText().toString().trim())
                    .addOnSuccessListener(r -> Toast.makeText(this, "Password reset email sent", Toast.LENGTH_LONG).show())
                    .addOnFailureListener(e -> Toast.makeText(this, "Could not send email: " + e.getMessage(), Toast.LENGTH_LONG).show());
        } catch (Exception e) {
            Toast.makeText(this, "Firebase is not configured", Toast.LENGTH_LONG).show();
        }
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
