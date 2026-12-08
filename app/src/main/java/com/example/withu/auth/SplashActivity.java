package com.example.withu.auth;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.withu.MainActivity;
import com.example.withu.R;
import com.google.firebase.auth.FirebaseAuth;

public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Skip welcome screen if user is already signed in
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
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