package com.example.withu.safety;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.withu.R;
import com.example.withu.contacts.AppDatabase;
import com.example.withu.contacts.ContactEntity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ReachedSafelyActivity extends AppCompatActivity {

    private static final int REQ_NOTIF_PERMISSION = 201;

    private RelativeLayout cardActiveCountdown, cardTimerSetup;
    private TextView tvRemainingTime, tvActiveTimerSub, tvMessagePreview, tvLastCheckinStatus;
    private EditText etDestination, etEtaMinutes;

    private SharedPreferences prefs;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private final Runnable countdownUpdater = new Runnable() {
        @Override
        public void run() {
            long endTime = prefs.getLong("arrival_end_time", 0L);
            if (endTime <= 0L) return;

            long remainingMs = endTime - System.currentTimeMillis();
            if (remainingMs <= 0L) {
                tvRemainingTime.setText(R.string.time_up_status);
                tvRemainingTime.setTextSize(20f);
            } else {
                long totalSec = remainingMs / 1000L;
                long mins = totalSec / 60L;
                long secs = totalSec % 60L;
                tvRemainingTime.setTextSize(32f);
                tvRemainingTime.setText(String.format(Locale.getDefault(), "%02d:%02d", mins, secs));
                uiHandler.postDelayed(this, 1000L);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reached_safely);

        prefs = getSharedPreferences("WithUPrefs", MODE_PRIVATE);
        SafetyReminderReceiver.createNotificationChannel(this);
        requestNotificationPermissionIfNeeded();

        TextView tvBackSafe = findViewById(R.id.tvBackSafe);
        cardActiveCountdown = findViewById(R.id.cardActiveCountdown);
        cardTimerSetup = findViewById(R.id.cardTimerSetup);
        tvRemainingTime = findViewById(R.id.tvRemainingTime);
        tvActiveTimerSub = findViewById(R.id.tvActiveTimerSub);
        tvMessagePreview = findViewById(R.id.tvMessagePreview);
        tvLastCheckinStatus = findViewById(R.id.tvLastCheckinStatus);

        etDestination = findViewById(R.id.etDestination);
        etEtaMinutes = findViewById(R.id.etEtaMinutes);

        AppCompatButton btnStartArrivalTimer = findViewById(R.id.btnStartArrivalTimer);
        AppCompatButton btnCancelArrivalTimer = findViewById(R.id.btnCancelArrivalTimer);
        AppCompatButton btnSendSmsSafe = findViewById(R.id.btnSendSmsSafe);
        AppCompatButton btnCopySafeMsg = findViewById(R.id.btnCopySafeMsg);
        AppCompatButton btnMarkReached = findViewById(R.id.btnMarkReached);

        String passedDest = getIntent().getStringExtra(SafetyReminderReceiver.EXTRA_DESTINATION);
        if (!TextUtils.isEmpty(passedDest)) {
            etDestination.setText(passedDest);
        }

        tvBackSafe.setOnClickListener(v -> finish());

        // Destination chips
        findViewById(R.id.chipDestHome).setOnClickListener(v -> etDestination.setText(R.string.preset_dest_home));
        findViewById(R.id.chipDestUni).setOnClickListener(v -> etDestination.setText(R.string.preset_dest_uni));
        findViewById(R.id.chipDestHostel).setOnClickListener(v -> etDestination.setText(R.string.preset_dest_hostel));

        // Time chips
        findViewById(R.id.chipTime1m).setOnClickListener(v -> etEtaMinutes.setText("1"));
        findViewById(R.id.chipTime15m).setOnClickListener(v -> etEtaMinutes.setText("15"));
        findViewById(R.id.chipTime30m).setOnClickListener(v -> etEtaMinutes.setText("30"));
        findViewById(R.id.chipTime60m).setOnClickListener(v -> etEtaMinutes.setText("60"));

        etDestination.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateMessagePreview();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        btnStartArrivalTimer.setOnClickListener(v -> startArrivalTimer());
        btnCancelArrivalTimer.setOnClickListener(v -> cancelArrivalTimer(true));
        btnSendSmsSafe.setOnClickListener(v -> sendSafeSms());
        btnCopySafeMsg.setOnClickListener(v -> copySafeMessageToClipboard());
        btnMarkReached.setOnClickListener(v -> confirmReachedSafely());

        updateMessagePreview();
        refreshTimerStateUi();
        refreshLastCheckinUi();
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        REQ_NOTIF_PERMISSION
                );
            }
        }
    }

    private String getCurrentDestination() {
        String dest = etDestination.getText().toString().trim();
        return dest.isEmpty() ? getString(R.string.default_destination) : dest;
    }

    private String buildSafeMessage() {
        return getString(R.string.safe_sms_template, getCurrentDestination());
    }

    private void updateMessagePreview() {
        tvMessagePreview.setText(buildSafeMessage());
    }

    private void startArrivalTimer() {
        String minStr = etEtaMinutes.getText().toString().trim();
        int minutes = 0;
        try {
            minutes = Integer.parseInt(minStr);
        } catch (NumberFormatException ignored) {
        }

        if (minutes < 1) {
            etEtaMinutes.setError(getString(R.string.err_invalid_minutes));
            return;
        }

        String destination = getCurrentDestination();
        long triggerAtMillis = System.currentTimeMillis() + (minutes * 60_000L);

        prefs.edit()
                .putLong("arrival_end_time", triggerAtMillis)
                .putString("arrival_destination", destination)
                .putBoolean("arrival_timer_due", false)
                .apply();

        scheduleAlarm(triggerAtMillis, destination);
        Toast.makeText(this, getString(R.string.msg_timer_started_format, minutes), Toast.LENGTH_SHORT).show();
        refreshTimerStateUi();
    }

    private void scheduleAlarm(long triggerAtMillis, String destination) {
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Intent intent = new Intent(this, SafetyReminderReceiver.class);
        intent.putExtra(SafetyReminderReceiver.EXTRA_DESTINATION, destination);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                this,
                SafetyReminderReceiver.NOTIFICATION_ID,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
    }

    private void cancelArrivalTimer(boolean showToast) {
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            Intent intent = new Intent(this, SafetyReminderReceiver.class);
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    this,
                    SafetyReminderReceiver.NOTIFICATION_ID,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            alarmManager.cancel(pendingIntent);
        }

        NotificationManagerCompat.from(this).cancel(SafetyReminderReceiver.NOTIFICATION_ID);
        uiHandler.removeCallbacks(countdownUpdater);

        prefs.edit()
                .remove("arrival_end_time")
                .remove("arrival_destination")
                .putBoolean("arrival_timer_due", false)
                .apply();

        if (showToast) {
            Toast.makeText(this, R.string.msg_timer_cancelled, Toast.LENGTH_SHORT).show();
        }
        refreshTimerStateUi();
    }

    private void refreshTimerStateUi() {
        long endTime = prefs.getLong("arrival_end_time", 0L);
        String savedDest = prefs.getString("arrival_destination", getCurrentDestination());

        if (endTime > 0L) {
            cardActiveCountdown.setVisibility(View.VISIBLE);
            cardTimerSetup.setVisibility(View.GONE);
            tvActiveTimerSub.setText(getString(R.string.active_timer_sub_format, savedDest));
            uiHandler.removeCallbacks(countdownUpdater);
            uiHandler.post(countdownUpdater);
        } else {
            cardActiveCountdown.setVisibility(View.GONE);
            cardTimerSetup.setVisibility(View.VISIBLE);
            uiHandler.removeCallbacks(countdownUpdater);
        }
    }

    private void sendSafeSms() {
        String message = buildSafeMessage();
        List<ContactEntity> contacts = AppDatabase.getInstance(this).contactDao().getAllContacts();

        StringBuilder recipients = new StringBuilder();
        for (int i = 0; i < contacts.size(); i++) {
            if (i > 0) recipients.append(";");
            recipients.append(contacts.get(i).phone);
        }

        if (recipients.length() == 0) {
            Toast.makeText(this, R.string.msg_no_contacts_sms, Toast.LENGTH_SHORT).show();
        }

        Intent smsIntent = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + recipients));
        smsIntent.putExtra("sms_body", message);
        startActivity(smsIntent);

        confirmReachedSafely();
    }

    private void copySafeMessageToClipboard() {
        String message = buildSafeMessage();
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("WithU Safe Message", message));
            Toast.makeText(this, R.string.msg_copied_clipboard, Toast.LENGTH_LONG).show();
        }
        confirmReachedSafely();
    }

    private void confirmReachedSafely() {
        String timestamp = new SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()).format(new Date());
        String destination = getCurrentDestination();

        prefs.edit().putString("last_safe_checkin", destination + " at " + timestamp).apply();

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            Map<String, Object> statusMap = new HashMap<>();
            statusMap.put("status", "SAFE");
            statusMap.put("destination", destination);
            statusMap.put("timestamp", timestamp);

            FirebaseDatabase.getInstance()
                    .getReference("users")
                    .child(user.getUid())
                    .child("safety_status")
                    .setValue(statusMap);
        }

        cancelArrivalTimer(false);
        refreshLastCheckinUi();
        Toast.makeText(this, R.string.msg_marked_safe, Toast.LENGTH_SHORT).show();
    }

    private void refreshLastCheckinUi() {
        String lastCheckin = prefs.getString("last_safe_checkin", null);
        if (!TextUtils.isEmpty(lastCheckin)) {
            tvLastCheckinStatus.setVisibility(View.VISIBLE);
            tvLastCheckinStatus.setText(getString(R.string.last_checkin_format, lastCheckin));
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        uiHandler.removeCallbacks(countdownUpdater);
    }
}