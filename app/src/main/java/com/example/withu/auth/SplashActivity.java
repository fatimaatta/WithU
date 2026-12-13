package com.example.withu.auth;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;

import com.example.withu.R;
import com.example.withu.UI.activity_fragment.MainActivityFragment;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FirebaseAuth mAuth = FirebaseAuth.getInstance();
        FirebaseUser currentUser = mAuth.getCurrentUser();

        // Only skip welcome screen if user is signed in AND their email is verified
        if (currentUser != null) {
            if (currentUser.isEmailVerified()) {
                startActivity(new Intent(this, MainActivityFragment.class));
                finish();
                return;
            } else {
                // Clear any lingering unverified session
                mAuth.signOut();
            }
        }

        setContentView(R.layout.activity_splash2);

        AppCompatButton btnGetStarted = findViewById(R.id.btnGetStarted);
        AppCompatButton btnAlreadyHaveAccount = findViewById(R.id.btnAlreadyHaveAccount);

        btnGetStarted.setOnClickListener(v ->
                startActivity(new Intent(SplashActivity.this, RegisterActivity.class)));

        btnAlreadyHaveAccount.setOnClickListener(v ->
                startActivity(new Intent(SplashActivity.this, LoginActivity.class)));
    }
}