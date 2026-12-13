package com.example.withu.UI.activity_fragment;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.example.withu.R;
import com.example.withu.auth.LoginActivity;
import com.example.withu.sos.ShakeDetector;
import com.example.withu.sos.SosManager;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;

public class MainActivityFragment extends AppCompatActivity {

    private TextView tvToolbarTitle;
    private TextView btnToolbarBack;
    private ImageView ivToolbarLogo;
    private BottomNavigationView bottomNavigation;
    private FirebaseAuth mAuth;

    private ShakeDetector shakeDetector;
    private SosManager sosManager;

    private boolean isSyncingBottomNav = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main_fragment);

        mAuth = FirebaseAuth.getInstance();
        if (mAuth.getCurrentUser() == null || !mAuth.getCurrentUser().isEmailVerified()) {
            mAuth.signOut();
            goToLogin();
            return;
        }

        sosManager = SosManager.getInstance(this);
        shakeDetector = new ShakeDetector(this, () -> {
            if (!sosManager.isSosActive()) {
                sosManager.triggerSos(this);
                Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
                if (current instanceof HomeFragment) {
                    ((HomeFragment) current).refreshSosButtonUi();
                }
            }
        });

        tvToolbarTitle = findViewById(R.id.tvToolbarTitle);
        ivToolbarLogo = findViewById(R.id.ivToolbarLogo);
        btnToolbarBack = findViewById(R.id.btnToolbarBack);
        TextView btnToolbarLogout = findViewById(R.id.btnToolbarLogout);
        bottomNavigation = findViewById(R.id.bottomNavigation);

        btnToolbarBack.setOnClickListener(v -> handleBackNavigation());
        btnToolbarLogout.setOnClickListener(v -> confirmLogout());
        setupSystemBackHandler();

        getSupportFragmentManager().addOnBackStackChangedListener(this::syncUiWithCurrentFragment);

        if (savedInstanceState == null) {
            loadFragment(new HomeFragment(), getString(R.string.app_name), false);
            syncUiWithCurrentFragment();
        }

        bottomNavigation.setOnItemSelectedListener(item -> {
            if (isSyncingBottomNav) return true;

            int id = item.getItemId();
            Fragment currentFragment = getSupportFragmentManager().findFragmentById(R.id.fragment_container);

            if (id == R.id.nav_home) {
                getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
                if (!(currentFragment instanceof HomeFragment)) {
                    loadFragment(new HomeFragment(), getString(R.string.app_name), false);
                }
                syncUiWithCurrentFragment();
                return true;
            } else if (id == R.id.nav_contacts) {
                if (!(currentFragment instanceof ContactsFragment)) {
                    loadFragment(new ContactsFragment(), getString(R.string.contacts_title), true);
                }
                return true;
            } else if (id == R.id.nav_safe) {
                if (!(currentFragment instanceof ReachedSafelyFragment)) {
                    loadFragment(new ReachedSafelyFragment(), getString(R.string.safe_title), true);
                }
                return true;
            } else if (id == R.id.nav_settings) {
                if (!(currentFragment instanceof SettingsFragment)) {
                    loadFragment(new SettingsFragment(), getString(R.string.settings_title), true);
                }
                return true;
            }
            return false;
        });

        if ("safe".equals(getIntent().getStringExtra("open_tab"))) {
            bottomNavigation.setSelectedItemId(R.id.nav_safe);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean enabled = getSharedPreferences("WithUPrefs", MODE_PRIVATE)
                .getBoolean("shake_sos_enabled", true);
        updateShakeListenerState(enabled);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (shakeDetector != null) {
            shakeDetector.stop();
        }
    }

    public void updateShakeListenerState(boolean enabled) {
        if (shakeDetector == null) return;
        if (enabled) {
            shakeDetector.start();
        } else {
            shakeDetector.stop();
        }
    }

    private void setupSystemBackHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (!handleBackNavigation()) {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    private boolean handleBackNavigation() {
        if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
            getSupportFragmentManager().popBackStack();
            return true;
        }
        return false;
    }

    private void syncUiWithCurrentFragment() {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        boolean isHome = (current instanceof HomeFragment) || (current == null);

        // Home: show flower logo, hide back button
        // Any other screen (Contacts, Safe, Settings, Location, FakeCall, Recordings): show ←, hide logo
        if (btnToolbarBack != null) {
            btnToolbarBack.setVisibility(isHome ? View.GONE : View.VISIBLE);
        }
        if (ivToolbarLogo != null) {
            ivToolbarLogo.setVisibility(isHome ? View.VISIBLE : View.GONE);
        }

        isSyncingBottomNav = true;
        if (current instanceof HomeFragment) {
            tvToolbarTitle.setText(getString(R.string.app_name));
            bottomNavigation.setSelectedItemId(R.id.nav_home);
        } else if (current instanceof ContactsFragment) {
            tvToolbarTitle.setText(getString(R.string.contacts_title));
            bottomNavigation.setSelectedItemId(R.id.nav_contacts);
        } else if (current instanceof ReachedSafelyFragment) {
            tvToolbarTitle.setText(getString(R.string.safe_title));
            bottomNavigation.setSelectedItemId(R.id.nav_safe);
        } else if (current instanceof SettingsFragment) {
            tvToolbarTitle.setText(getString(R.string.settings_title));
            bottomNavigation.setSelectedItemId(R.id.nav_settings);
        }
        isSyncingBottomNav = false;
    }

    public void loadFragment(Fragment fragment, String toolbarTitle, boolean addToBackStack) {
        tvToolbarTitle.setText(toolbarTitle);
        FragmentTransaction transaction = getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, fragment);
        if (addToBackStack) {
            transaction.addToBackStack(fragment.getClass().getSimpleName());
        }
        transaction.commit();
        getSupportFragmentManager().executePendingTransactions();
        syncUiWithCurrentFragment();
    }

    public void openFakeCallFragment() {
        loadFragment(new FakeCallFragment(), getString(R.string.fake_call_title), true);
    }

    public void selectBottomTab(int menuItemId) {
        bottomNavigation.setSelectedItemId(menuItemId);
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
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}