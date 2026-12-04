package com.pennytrack.app;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;

public class RegisterActivity extends AppCompatActivity {
    private EditText etName, etAge, etAccount, etEmail, etPassword;
    private RadioGroup rgGender;
    private Button btnRegister;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_register);
        etName = findViewById(R.id.etName);
        etAge = findViewById(R.id.etAge);
        etAccount = findViewById(R.id.etAccount);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        rgGender = findViewById(R.id.rgGender);
        btnRegister = findViewById(R.id.btnRegister);
        btnRegister.setOnClickListener(v -> register());
        findViewById(R.id.tvLogin).setOnClickListener(v -> finish());
    }

    private void register() {
        final String name = etName.getText().toString().trim();
        final String account = etAccount.getText().toString().trim();
        final String email = etEmail.getText().toString().trim();
        String pw = etPassword.getText().toString();
        int age;
        try { age = Integer.parseInt(etAge.getText().toString().trim()); } catch (Exception e) { age = -1; }
        if (name.isEmpty()) { etName.setError("Enter your name"); return; }
        if (age < 5 || age > 120) { etAge.setError("Enter a valid age"); return; }
        if (rgGender.getCheckedRadioButtonId() == -1) { Toast.makeText(this, "Select a gender", Toast.LENGTH_SHORT).show(); return; }
        if (account.isEmpty()) { etAccount.setError("Enter an account name"); return; }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) { etEmail.setError("Enter a valid email"); return; }
        if (pw.length() < 6) { etPassword.setError("At least 6 characters"); return; }

        final int fAge = age;
        final String gender = rgGender.getCheckedRadioButtonId() == R.id.rbMale ? "Male"
                : rgGender.getCheckedRadioButtonId() == R.id.rbFemale ? "Female" : "Other";
        btnRegister.setEnabled(false);
        btnRegister.setText("Creating account...");

        final Runnable doLocalRegister = () -> {
            Repo repo = Repo.get(this);
            repo.saveProfile(name, gender, fAge, account, email);
            repo.seedIfEmpty();
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        };

        try {
            FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, pw)
                    .addOnSuccessListener(r -> {
                        Repo repo = Repo.get(this);
                        repo.saveProfile(name, gender, fAge, account, email);
                        repo.seedIfEmpty();
                        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                    })
                    .addOnFailureListener(e -> {
                        if (e != null && e.getMessage() != null && e.getMessage().contains("not initialized")) {
                            doLocalRegister.run();
                        } else {
                            btnRegister.setEnabled(true);
                            btnRegister.setText("Create account");
                            Toast.makeText(this, "Registration failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
        } catch (Exception ex) {
            doLocalRegister.run();
        }
    }
}
