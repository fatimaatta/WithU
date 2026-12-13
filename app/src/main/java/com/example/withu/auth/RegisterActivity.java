package com.example.withu.auth;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.withu.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;
import java.util.Map;

public class RegisterActivity extends AppCompatActivity {

    private EditText etRegName, etRegPhone, etRegEmail, etRegPassword;
    private Button btnRegister;
    private ProgressBar pbRegister;
    private TextView tvGoToLogin;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        mAuth = FirebaseAuth.getInstance();

        etRegName = findViewById(R.id.etRegName);
        etRegPhone = findViewById(R.id.etRegPhone);
        etRegEmail = findViewById(R.id.etRegEmail);
        etRegPassword = findViewById(R.id.etRegPassword);
        btnRegister = findViewById(R.id.btnRegister);
        pbRegister = findViewById(R.id.pbRegister);
        tvGoToLogin = findViewById(R.id.tvGoToLogin);
        TextView tvBackRegister = findViewById(R.id.tvBackRegister);
        tvBackRegister.setOnClickListener(v -> finish());

        btnRegister.setOnClickListener(v -> registerUser());
        tvGoToLogin.setOnClickListener(v -> finish());
    }

    private void registerUser() {
        String name = etRegName.getText().toString().trim();
        String phone = etRegPhone.getText().toString().trim();
        String email = etRegEmail.getText().toString().trim();
        String password = etRegPassword.getText().toString().trim();

        if (TextUtils.isEmpty(name)) {
            etRegName.setError(getString(R.string.err_name_required));
            return;
        }
        if (TextUtils.isEmpty(phone) || phone.length() < 10) {
            etRegPhone.setError(getString(R.string.err_invalid_phone));
            return;
        }
        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etRegEmail.setError(getString(R.string.err_invalid_email));
            return;
        }
        if (password.length() < 6) {
            etRegPassword.setError(getString(R.string.err_short_password));
            return;
        }

        setLoading(true);
        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser user = authResult.getUser();
                    if (user != null) {
                        String uid = user.getUid();
                        Map<String, Object> profile = new HashMap<>();
                        profile.put("name", name);
                        profile.put("phone", phone);
                        profile.put("email", email);

                        // 1. Save user profile while still signed in
                        FirebaseDatabase.getInstance()
                                .getReference("users")
                                .child(uid)
                                .child("profile")
                                .setValue(profile)
                                .addOnCompleteListener(dbTask -> {
                                    // 2. Send verification email, then sign out and route to Login
                                    user.sendEmailVerification()
                                            .addOnCompleteListener(verifyTask -> {
                                                mAuth.signOut();
                                                setLoading(false);
                                                showVerificationSentDialog(email, verifyTask.isSuccessful());
                                            });
                                });
                    } else {
                        setLoading(false);
                    }
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void setLoading(boolean isLoading) {
        btnRegister.setEnabled(!isLoading);
        btnRegister.setBackgroundTintList(isLoading
                ? ColorStateList.valueOf(Color.parseColor("#C86D73"))
                : null);
        btnRegister.setText(isLoading ? "" : getString(R.string.btn_register));
        pbRegister.setVisibility(isLoading ? View.VISIBLE : View.GONE);
    }

    private void showVerificationSentDialog(String email, boolean emailSent) {
        String message = emailSent
                ? "Your account has been created! We sent a verification link to " + email + ". Please check your inbox (or Spam folder) and verify your email before logging in."
                : "Your account was created, but we couldn't send the verification email right now. Please try logging in to resend it.";

        new AlertDialog.Builder(this)
                .setTitle("Verify Your Email")
                .setMessage(message)
                .setPositiveButton("Go to Login", (dialog, which) -> {
                    Intent intent = new Intent(RegisterActivity.this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setCancelable(false)
                .show();
    }
}