package com.example.withu.UI.activity_fragment;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

import com.example.withu.R;
import com.example.withu.contacts.AppDatabase;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class HomeFragment extends Fragment {

    private TextView tvUserGreeting, tvContactsSubtitle, tvShakeState;
    private SwitchCompat switchShakeSos;
    private SharedPreferences prefs;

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

        tvUserGreeting = view.findViewById(R.id.tvUserGreeting);
        tvContactsSubtitle = view.findViewById(R.id.tvContactsSubtitle);
        tvShakeState = view.findViewById(R.id.tvShakeState);
        switchShakeSos = view.findViewById(R.id.switchShakeSos);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            loadUserProfile(user.getUid());
        }

        setupShakeToggle();

        view.findViewById(R.id.btnSos).setOnClickListener(v ->
                Toast.makeText(getContext(), R.string.msg_sos_coming_soon, Toast.LENGTH_SHORT).show());

        view.findViewById(R.id.cardCurrentLocation).setOnClickListener(v ->
                Toast.makeText(getContext(), R.string.msg_location_coming_soon, Toast.LENGTH_SHORT).show());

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
        });
    }
}