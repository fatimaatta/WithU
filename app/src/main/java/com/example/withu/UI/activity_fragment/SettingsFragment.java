package com.example.withu.UI.activity_fragment;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.withu.R;
import com.example.withu.auth.LoginActivity;
import com.example.withu.sos.SosManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class SettingsFragment extends Fragment {

    private TextView tvSettingsEmail;
    private EditText etSettingsName, etSettingsPhone;
    private AppCompatButton btnUpdateProfile, btnManualRecord, btnViewRecordings,
            btnResetPasswordSettings, btnLogoutSettings;

    private FirebaseAuth mAuth;
    private DatabaseReference profileRef;
    private SosManager sosManager;

    private final ActivityResultLauncher<String> micPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    toggleDiscreetRecording();
                } else if (isAdded()) {
                    Toast.makeText(getContext(), "Microphone permission is required for discreet recording", Toast.LENGTH_LONG).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mAuth = FirebaseAuth.getInstance();
        sosManager = SosManager.getInstance(requireContext());

        tvSettingsEmail = view.findViewById(R.id.tvSettingsEmail);
        etSettingsName = view.findViewById(R.id.etSettingsName);
        etSettingsPhone = view.findViewById(R.id.etSettingsPhone);
        btnUpdateProfile = view.findViewById(R.id.btnUpdateProfile);
        btnManualRecord = view.findViewById(R.id.btnManualRecord);
        btnViewRecordings = view.findViewById(R.id.btnViewRecordings);
        btnResetPasswordSettings = view.findViewById(R.id.btnResetPasswordSettings);
        btnLogoutSettings = view.findViewById(R.id.btnLogoutSettings);

        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            if (user.getEmail() != null) {
                tvSettingsEmail.setText(user.getEmail());
            }
            profileRef = FirebaseDatabase.getInstance()
                    .getReference("users")
                    .child(user.getUid())
                    .child("profile");
            loadProfileData();
        }

        btnUpdateProfile.setOnClickListener(v -> saveProfileChanges());

        btnManualRecord.setOnClickListener(v -> toggleDiscreetRecording());

        btnViewRecordings.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivityFragment) {
                ((MainActivityFragment) getActivity()).loadFragment(
                        new SosRecordingsFragment(),
                        "Saved Recordings",
                        true
                );
            }
        });

        btnResetPasswordSettings.setOnClickListener(v -> sendPasswordResetEmail());

        btnLogoutSettings.setOnClickListener(v -> confirmLogout());

        refreshManualRecordButtonUi();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshManualRecordButtonUi();
    }

    private void toggleDiscreetRecording() {
        if (sosManager.isManualRecordingActive()) {
            sosManager.stopManualRecording();
            refreshManualRecordButtonUi();
            return;
        }

        if (sosManager.isSosActive() || sosManager.isAudioRecording()) {
            Toast.makeText(getContext(), "Audio recording is already active", Toast.LENGTH_SHORT).show();
            refreshManualRecordButtonUi();
            return;
        }

        boolean hasMicPermission = ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;

        if (!hasMicPermission) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
            return;
        }

        sosManager.startManualRecording();
        refreshManualRecordButtonUi();
    }

    private void refreshManualRecordButtonUi() {
        if (btnManualRecord == null || sosManager == null) return;
        boolean recording = sosManager.isManualRecordingActive();
        if (recording) {
            btnManualRecord.setText("Stop Discreet Recording");
            btnManualRecord.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#C86D73")));
        } else {
            btnManualRecord.setText("Start Discreet Audio Recording");
            btnManualRecord.setBackgroundTintList(null);
        }
    }

    private void loadProfileData() {
        if (profileRef == null) return;
        profileRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!isAdded()) return;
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

    private void saveProfileChanges() {
        if (profileRef == null) return;
        String name = etSettingsName.getText().toString().trim();
        String phone = etSettingsPhone.getText().toString().trim();

        if (TextUtils.isEmpty(name)) {
            etSettingsName.setError("Name is required");
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("name", name);
        updates.put("phone", phone);

        profileRef.updateChildren(updates)
                .addOnSuccessListener(unused -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Profile updated", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Failed to update profile", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void sendPasswordResetEmail() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null || TextUtils.isEmpty(user.getEmail())) return;

        mAuth.sendPasswordResetEmail(user.getEmail())
                .addOnSuccessListener(unused -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Password reset email sent", Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Failed to send reset email", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void confirmLogout() {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.dialog_logout_title)
                .setMessage(R.string.dialog_logout_msg)
                .setPositiveButton(R.string.btn_logout, (dialog, which) -> {
                    mAuth.signOut();
                    Intent intent = new Intent(requireContext(), LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    requireActivity().finish();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }
}