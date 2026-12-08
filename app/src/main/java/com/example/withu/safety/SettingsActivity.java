package com.example.withu.safety;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.SwitchCompat;

import com.example.withu.R;
import com.example.withu.auth.LoginActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class SettingsActivity extends AppCompatActivity {

    private EditText etSettingsName, etSettingsPhone;
    private DatabaseReference profileRef;
    private FirebaseAuth mAuth;
    private FirebaseUser currentUser;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        mAuth = FirebaseAuth.getInstance();
        currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            finish();
            return;
        }

        profileRef = FirebaseDatabase.getInstance()
                .getReference("users")
                .child(currentUser.getUid())
                .child("profile");

        TextView tvBackSettings = findViewById(R.id.tvBackSettings);
        TextView tvSettingsEmail = findViewById(R.id.tvSettingsEmail);
        etSettingsName = findViewById(R.id.etSettingsName);
        etSettingsPhone = findViewById(R.id.etSettingsPhone);
        SwitchCompat switchSettingsShake = findViewById(R.id.switchSettingsShake);
        AppCompatButton btnUpdateProfile = findViewById(R.id.btnUpdateProfile);
        AppCompatButton btnResetPasswordSettings = findViewById(R.id.btnResetPasswordSettings);
        AppCompatButton btnLogoutSettings = findViewById(R.id.btnLogoutSettings);

        tvSettingsEmail.setText(currentUser.getEmail());

        SharedPreferences prefs = getSharedPreferences("WithUPrefs", MODE_PRIVATE);
        switchSettingsShake.setChecked(prefs.getBoolean("shake_sos_enabled", true));
        switchSettingsShake.setOnCheckedChangeListener((buttonView, isChecked) ->
                prefs.edit().putBoolean("shake_sos_enabled", isChecked).apply());

        loadProfile();

        tvBackSettings.setOnClickListener(v -> finish());
        btnUpdateProfile.setOnClickListener(v -> saveProfile());

        btnResetPasswordSettings.setOnClickListener(v -> {
            if (currentUser.getEmail() != null) {
                mAuth.sendPasswordResetEmail(currentUser.getEmail())
                        .addOnSuccessListener(unused ->
                                Toast.makeText(this, R.string.msg_reset_sent, Toast.LENGTH_SHORT).show());
            }
        });

        btnLogoutSettings.setOnClickListener(v -> {
            mAuth.signOut();
            Intent intent = new Intent(SettingsActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    private void loadProfile() {
        profileRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                String name = snapshot.child("name").getValue(String.class);
                String phone = snapshot.child("phone").getValue(String.class);
                if (name != null) etSettingsName.setText(name);
                if (phone != null) etSettingsPhone.setText(phone);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
            }
        });
    }

    private void saveProfile() {
        String name = etSettingsName.getText().toString().trim();
        String phone = etSettingsPhone.getText().toString().trim();

        if (TextUtils.isEmpty(name)) {
            etSettingsName.setError(getString(R.string.err_name_required));
            return;
        }
        if (phone.length() < 10) {
            etSettingsPhone.setError(getString(R.string.err_invalid_phone));
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("name", name);
        updates.put("phone", phone);

        profileRef.updateChildren(updates).addOnSuccessListener(unused ->
                Toast.makeText(this, R.string.msg_profile_updated, Toast.LENGTH_SHORT).show());
    }
}