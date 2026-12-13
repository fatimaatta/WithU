package com.example.withu.UI.activity_fragment;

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
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.withu.R;
import com.example.withu.contacts.AppDatabase;
import com.example.withu.contacts.ContactEntity;
import com.example.withu.safety.SafetyReminderReceiver;
import com.example.withu.safety.SafetyTimerService;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ReachedSafelyFragment extends Fragment {

    private RelativeLayout cardActiveCountdown, cardTimerSetup;
    private TextView tvRemainingTime, tvActiveTimerSub, tvMessagePreview, tvLastCheckinStatus;
    private EditText etDestination, etEtaMinutes;

    private SharedPreferences prefs;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private final Runnable countdownUpdater = new Runnable() {
        @Override
        public void run() {
            if (!isAdded()) return;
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

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_reached_safely, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        prefs = requireContext().getSharedPreferences("WithUPrefs", Context.MODE_PRIVATE);
        SafetyReminderReceiver.createNotificationChannel(requireContext());
        requestNotificationPermissionIfNeeded();

        cardActiveCountdown = view.findViewById(R.id.cardActiveCountdown);
        cardTimerSetup = view.findViewById(R.id.cardTimerSetup);
        tvRemainingTime = view.findViewById(R.id.tvRemainingTime);
        tvActiveTimerSub = view.findViewById(R.id.tvActiveTimerSub);
        tvMessagePreview = view.findViewById(R.id.tvMessagePreview);
        tvLastCheckinStatus = view.findViewById(R.id.tvLastCheckinStatus);

        etDestination = view.findViewById(R.id.etDestination);
        etEtaMinutes = view.findViewById(R.id.etEtaMinutes);

        view.findViewById(R.id.chipDestHome).setOnClickListener(v -> etDestination.setText(R.string.preset_dest_home));
        view.findViewById(R.id.chipDestUni).setOnClickListener(v -> etDestination.setText(R.string.preset_dest_uni));
        view.findViewById(R.id.chipDestHostel).setOnClickListener(v -> etDestination.setText(R.string.preset_dest_hostel));

        view.findViewById(R.id.chipTime1m).setOnClickListener(v -> etEtaMinutes.setText("1"));
        view.findViewById(R.id.chipTime15m).setOnClickListener(v -> etEtaMinutes.setText("15"));
        view.findViewById(R.id.chipTime30m).setOnClickListener(v -> etEtaMinutes.setText("30"));
        view.findViewById(R.id.chipTime60m).setOnClickListener(v -> etEtaMinutes.setText("60"));

        etDestination.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateMessagePreview();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        view.findViewById(R.id.btnStartArrivalTimer).setOnClickListener(v -> startArrivalTimer());
        view.findViewById(R.id.btnCancelArrivalTimer).setOnClickListener(v -> cancelArrivalTimer(true));
        view.findViewById(R.id.btnSendSmsSafe).setOnClickListener(v -> sendSafeSms());
        view.findViewById(R.id.btnCopySafeMsg).setOnClickListener(v -> copySafeMessageToClipboard());
        view.findViewById(R.id.btnMarkReached).setOnClickListener(v -> confirmReachedSafely());

        updateMessagePreview();
        refreshTimerStateUi();
        refreshLastCheckinUi();
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 201);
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
        SafetyTimerService.startTimerService(requireContext());

        Toast.makeText(getContext(), getString(R.string.msg_timer_started_format, minutes), Toast.LENGTH_SHORT).show();
        refreshTimerStateUi();
    }

    private void scheduleAlarm(long triggerAtMillis, String destination) {
        AlarmManager alarmManager = (AlarmManager) requireContext().getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Intent receiverIntent = new Intent(requireContext(), SafetyReminderReceiver.class);
        receiverIntent.putExtra(SafetyReminderReceiver.EXTRA_DESTINATION, destination);

        PendingIntent alarmPendingIntent = PendingIntent.getBroadcast(
                requireContext(),
                SafetyReminderReceiver.NOTIFICATION_ID,
                receiverIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent openAppIntent = new Intent(requireContext(), MainActivityFragment.class);
        openAppIntent.putExtra("open_tab", "safe");
        PendingIntent showIntent = PendingIntent.getActivity(
                requireContext(),
                SafetyReminderReceiver.NOTIFICATION_ID + 1,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        AlarmManager.AlarmClockInfo alarmClockInfo =
                new AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent);
        alarmManager.setAlarmClock(alarmClockInfo, alarmPendingIntent);
    }

    private void cancelArrivalTimer(boolean showToast) {
        AlarmManager alarmManager = (AlarmManager) requireContext().getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            Intent intent = new Intent(requireContext(), SafetyReminderReceiver.class);
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    requireContext(),
                    SafetyReminderReceiver.NOTIFICATION_ID,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            alarmManager.cancel(pendingIntent);
        }

        SafetyTimerService.stopTimerService(requireContext());
        NotificationManagerCompat.from(requireContext()).cancel(SafetyReminderReceiver.NOTIFICATION_ID);
        uiHandler.removeCallbacks(countdownUpdater);

        prefs.edit()
                .remove("arrival_end_time")
                .remove("arrival_destination")
                .putBoolean("arrival_timer_due", false)
                .apply();

        if (showToast && isAdded()) {
            Toast.makeText(getContext(), R.string.msg_timer_cancelled, Toast.LENGTH_SHORT).show();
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
        List<ContactEntity> contacts = AppDatabase.getInstance(requireContext()).contactDao().getAllContacts();

        StringBuilder recipients = new StringBuilder();
        for (int i = 0; i < contacts.size(); i++) {
            if (i > 0) recipients.append(";");
            recipients.append(contacts.get(i).phone);
        }

        if (recipients.length() == 0) {
            Toast.makeText(getContext(), R.string.msg_no_contacts_sms, Toast.LENGTH_SHORT).show();
        }

        Intent smsIntent = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + recipients));
        smsIntent.putExtra("sms_body", message);
        startActivity(smsIntent);

        confirmReachedSafely();
    }

    private void copySafeMessageToClipboard() {
        String message = buildSafeMessage();
        ClipboardManager clipboard = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("WithU Safe Message", message));
            Toast.makeText(getContext(), R.string.msg_copied_clipboard, Toast.LENGTH_LONG).show();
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
        Toast.makeText(getContext(), R.string.msg_marked_safe, Toast.LENGTH_SHORT).show();
    }

    private void refreshLastCheckinUi() {
        String lastCheckin = prefs.getString("last_safe_checkin", null);
        if (!TextUtils.isEmpty(lastCheckin)) {
            tvLastCheckinStatus.setVisibility(View.VISIBLE);
            tvLastCheckinStatus.setText(getString(R.string.last_checkin_format, lastCheckin));
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        uiHandler.removeCallbacks(countdownUpdater);
    }
}