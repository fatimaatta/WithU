package com.example.withu.UI;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.SwitchCompat;


import com.example.withu.R;
import com.example.withu.auth.LoginActivity;
import com.example.withu.fakecall.FakeCallActivity;

import com.example.withu.safety.ReachedSafelyActivity;
import com.example.withu.safety.SettingsActivity;

import com.example.withu.contacts.AppDatabase;
import com.example.withu.contacts.ContactsActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class MainActivity extends AppCompatActivity {

    private TextView tvUserGreeting, tvContactsSubtitle, tvShakeState;
    private SwitchCompat switchShakeSos;
    private FirebaseAuth mAuth;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        mAuth = FirebaseAuth.getInstance();
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            goToLogin();
            return;
        }

        prefs = getSharedPreferences("WithUPrefs", MODE_PRIVATE);

        tvUserGreeting = findViewById(R.id.tvUserGreeting);
        tvContactsSubtitle = findViewById(R.id.tvContactsSubtitle);
        tvShakeState = findViewById(R.id.tvShakeState);
        switchShakeSos = findViewById(R.id.switchShakeSos);

        TextView btnLogoutHeader = findViewById(R.id.btnLogoutHeader);
        AppCompatButton btnSos = findViewById(R.id.btnSos);
        RelativeLayout cardCurrentLocation = findViewById(R.id.cardCurrentLocation);
        RelativeLayout cardFakeCall = findViewById(R.id.cardFakeCall);
        RelativeLayout cardContacts = findViewById(R.id.cardContacts);

        TextView navContacts = findViewById(R.id.navContacts);
        TextView navSafe = findViewById(R.id.navSafe);
        TextView navSettings = findViewById(R.id.navSettings);

        loadUserProfile(currentUser.getUid());
        setupShakeToggle();

        btnLogoutHeader.setOnClickListener(v -> confirmLogout());

        btnSos.setOnClickListener(v ->
                Toast.makeText(this, R.string.msg_sos_coming_soon, Toast.LENGTH_SHORT).show());

        cardCurrentLocation.setOnClickListener(v ->
                Toast.makeText(this, R.string.msg_location_coming_soon, Toast.LENGTH_SHORT).show());

        cardFakeCall.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, FakeCallActivity.class)));

        cardContacts.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, ContactsActivity.class)));

        navContacts.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, ContactsActivity.class)));

        navSafe.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, ReachedSafelyActivity.class)));

        navSettings.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, SettingsActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        int count = AppDatabase.getInstance(this).contactDao().getContactCount();
        if (count > 0) {
            tvContactsSubtitle.setText(getString(R.string.card_contacts_count_format, count));
        } else {
            tvContactsSubtitle.setText(R.string.card_contacts_sub_default);
        }

        boolean isShakeEnabled = prefs.getBoolean("shake_sos_enabled", true);
        switchShakeSos.setChecked(isShakeEnabled);
        tvShakeState.setText(isShakeEnabled ? R.string.shake_status_on : R.string.shake_status_off);
    }

    private void loadUserProfile(String uid) {
        FirebaseDatabase.getInstance()
                .getReference("users")
                .child(uid)
                .child("profile")
                .child("name")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        String fullName = snapshot.getValue(String.class);
                        if (fullName != null && !fullName.trim().isEmpty()) {
                            String firstName = fullName.trim().split("\\s+")[0];
                            tvUserGreeting.setText(getString(R.string.dashboard_greeting_format, firstName));
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        // Keep default greeting on offline/error
                    }
                });
    }

    private void setupShakeToggle() {
        boolean isShakeEnabled = prefs.getBoolean("shake_sos_enabled", true);
        switchShakeSos.setChecked(isShakeEnabled);
        tvShakeState.setText(isShakeEnabled ? R.string.shake_status_on : R.string.shake_status_off);

        switchShakeSos.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("shake_sos_enabled", isChecked).apply();
            tvShakeState.setText(isChecked ? R.string.shake_status_on : R.string.shake_status_off);
        });
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_logout_title)
                .setMessage(R.string.dialog_logout_msg)
                .setPositiveButton(R.string.btn_logout, (dialog, which) -> {
                    mAuth.signOut();
                    goToLogin();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void goToLogin() {
        Intent intent = new Intent(MainActivity.this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}