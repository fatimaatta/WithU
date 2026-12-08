package com.example.withu.UI.activity_fragment;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.withu.R;
import com.example.withu.auth.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;

public class MainActivityFragment extends AppCompatActivity {

    private MaterialToolbar topToolbar;
    private BottomNavigationView bottomNavigation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main_fragment);

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        topToolbar = findViewById(R.id.topToolbar);
        bottomNavigation = findViewById(R.id.bottomNavigation);

        // Load default HomeFragment on first launch
        if (savedInstanceState == null) {
            if ("safe".equals(getIntent().getStringExtra("open_tab"))) {
                bottomNavigation.setSelectedItemId(R.id.nav_safe);
            }
            loadFragment(new HomeFragment(), getString(R.string.app_name), false);
        }

        bottomNavigation.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) {
                loadFragment(new HomeFragment(), getString(R.string.app_name), false);
                return true;
            } else if (id == R.id.nav_contacts) {
                loadFragment(new ContactsFragment(), getString(R.string.contacts_title), false);
                return true;
            } else if (id == R.id.nav_safe) {
                loadFragment(new ReachedSafelyFragment(), getString(R.string.safe_title), false);
                return true;
            } else if (id == R.id.nav_settings) {
                loadFragment(new SettingsFragment(), getString(R.string.settings_title), false);
                return true;
            }
            return false;
        });
    }

    public void loadFragment(Fragment fragment, String toolbarTitle, boolean addToBackStack) {
        topToolbar.setTitle(toolbarTitle);
        var transaction = getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, fragment);
        if (addToBackStack) {
            transaction.addToBackStack(null);
        }
        transaction.commit();
    }

    public void openFakeCallFragment() {
        loadFragment(new FakeCallFragment(), getString(R.string.fake_call_title), true);
    }

    public void selectBottomTab(int menuItemId) {
        bottomNavigation.setSelectedItemId(menuItemId);
    }
}