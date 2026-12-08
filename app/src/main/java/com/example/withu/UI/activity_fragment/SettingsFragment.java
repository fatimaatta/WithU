package com.example.withu.UI.activity_fragment;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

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

public class SettingsFragment extends Fragment {

    private EditText etSettingsName, etSettingsPhone;
    private DatabaseReference profileRef;
    private FirebaseAuth mAuth;
    private FirebaseUser currentUser;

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
        currentUser = mAuth.getCurrentUser();
        if (currentUser == null) return;

        profileRef = FirebaseDatabase.getInstance()
                .getReference("users")
                .child(currentUser.getUid())
                .child("profile");

        TextView tvSettingsEmail = view.findViewById(R.id.tvSettingsEmail);
        etSettingsName = view.findViewById(R.id.etSettingsName);
        etSettingsPhone = view.findViewById(R.id.etSettingsPhone);
        SwitchCompat switchSettingsShake = view.findViewById(R.id.switchSettingsShake);

        tvSettingsEmail.setText(currentUser.getEmail());

        SharedPreferences prefs = requireContext().getSharedPreferences("WithUPrefs", Context.MODE_PRIVATE);
        switchSettingsShake.setChecked(prefs.getBoolean("shake_sos_enabled", true));
        switchSettingsShake.setOnCheckedChangeListener((buttonView, isChecked) ->
                prefs.edit().putBoolean("shake_sos_enabled", isChecked).apply());

        loadProfile();

        view.findViewById(R.id.btnUpdateProfile).setOnClickListener(v -> saveProfile());

        view.findViewById(R.id.btnResetPasswordSettings).setOnClickListener(v -> {
            if (currentUser.getEmail() != null) {
                mAuth.sendPasswordResetEmail(currentUser.getEmail())
                        .addOnSuccessListener(unused -> {
                            if (isAdded()) {
                                Toast.makeText(getContext(), R.string.msg_reset_sent, Toast.LENGTH_SHORT).show();
                            }
                        });
            }
        });

        view.findViewById(R.id.btnLogoutSettings).setOnClickListener(v -> {
            mAuth.signOut();
            Intent intent = new Intent(requireContext(), LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            requireActivity().finish();
        });
    }

    private void loadProfile() {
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

        profileRef.updateChildren(updates).addOnSuccessListener(unused -> {
            if (isAdded()) {
                Toast.makeText(getContext(), R.string.msg_profile_updated, Toast.LENGTH_SHORT).show();
            }
        });
    }
}