package com.example.withu.UI.activity_fragment;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.withu.R;
import com.example.withu.contacts.AppDatabase;
import com.example.withu.sos.SosManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class HomeFragment extends Fragment {

    private TextView tvUserGreeting, tvContactsSubtitle, tvShakeState, tvSosHint;
    private AppCompatButton btnSos;
    private SwitchCompat switchShakeSos;
    private SharedPreferences prefs;
    private SosManager sosManager;

    private final ActivityResultLauncher<String[]> sosPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean fineLoc = result.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                Boolean coarseLoc = result.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false);
                if (Boolean.TRUE.equals(fineLoc) || Boolean.TRUE.equals(coarseLoc)) {
                    sosManager.triggerSos(requireContext());
                    refreshSosButtonUi();
                } else {
                    Toast.makeText(getContext(), R.string.err_sos_permissions, Toast.LENGTH_LONG).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        prefs = requireContext().getSharedPreferences("WithUPrefs", Context.MODE_PRIVATE);
        sosManager = SosManager.getInstance(requireContext());

        tvUserGreeting = view.findViewById(R.id.tvUserGreeting);
        tvContactsSubtitle = view.findViewById(R.id.tvContactsSubtitle);
        tvShakeState = view.findViewById(R.id.tvShakeState);
        tvSosHint = view.findViewById(R.id.tvSosHint);
        btnSos = view.findViewById(R.id.btnSos);
        switchShakeSos = view.findViewById(R.id.switchShakeSos);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            loadUserProfile(user.getUid());
        }

        setupShakeToggle();

        btnSos.setOnClickListener(v -> {
            if (sosManager.isSosActive()) {
                sosManager.stopSos();
                refreshSosButtonUi();
            } else {
                checkPermissionsAndTriggerSos();
            }
        });

        btnSos.setOnLongClickListener(v -> {
            if (getActivity() instanceof MainActivityFragment) {
                ((MainActivityFragment) getActivity()).loadFragment(
                        new SosRecordingsFragment(),
                        "SOS Evidence Vault",
                        true
                );
            }
            return true;
        });

        view.findViewById(R.id.cardCurrentLocation).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivityFragment) {
                ((MainActivityFragment) getActivity()).loadFragment(
                        new LocationFragment(),
                        getString(R.string.location_title),
                        true
                );
            }
        });

        view.findViewById(R.id.cardFakeCall).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivityFragment) {
                ((MainActivityFragment) getActivity()).openFakeCallFragment();
            }
        });

        view.findViewById(R.id.cardContacts).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivityFragment) {
                ((MainActivityFragment) getActivity()).selectBottomTab(R.id.nav_contacts);
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        int count = AppDatabase.getInstance(requireContext()).contactDao().getContactCount();
        if (count > 0) {
            tvContactsSubtitle.setText(getString(R.string.card_contacts_count_format, count));
        } else {
            tvContactsSubtitle.setText(R.string.card_contacts_sub_default);
        }

        // Keep switch synced if toggled inside SettingsFragment
        if (prefs != null && switchShakeSos != null && tvShakeState != null) {
            boolean isShakeEnabled = prefs.getBoolean("shake_sos_enabled", true);
            switchShakeSos.setChecked(isShakeEnabled);
            tvShakeState.setText(isShakeEnabled ? R.string.shake_status_on : R.string.shake_status_off);
        }

        sosManager.resumeTrackingIfActive();
        refreshSosButtonUi();
    }

    private void checkPermissionsAndTriggerSos() {
        boolean hasLoc = ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean hasSms = ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED;
        boolean hasMic = ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;

        if (hasLoc && hasSms && hasMic) {
            sosManager.triggerSos(requireContext());
            refreshSosButtonUi();
        } else {
            sosPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.SEND_SMS,
                    Manifest.permission.RECORD_AUDIO
            });
        }
    }

    public void refreshSosButtonUi() {
        if (btnSos == null || tvSosHint == null) return;
        if (sosManager.isSosActive()) {
            btnSos.setText(R.string.btn_stop_sos);
            if (sosManager.isAudioRecording()) {
                tvSosHint.setText(R.string.sos_active_rec_hint);
            } else {
                tvSosHint.setText(R.string.sos_active_no_mic_hint);
            }
        } else {
            btnSos.setText(R.string.btn_sos);
            tvSosHint.setText(R.string.sos_hint);
        }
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
                        if (!isAdded()) return;
                        String fullName = snapshot.getValue(String.class);
                        if (fullName != null && !fullName.trim().isEmpty()) {
                            String firstName = fullName.trim().split("\\s+")[0];
                            tvUserGreeting.setText(getString(R.string.dashboard_greeting_format, firstName));
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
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
            if (getActivity() instanceof MainActivityFragment) {
                ((MainActivityFragment) getActivity()).updateShakeListenerState(isChecked);
            }
        });
    }
}