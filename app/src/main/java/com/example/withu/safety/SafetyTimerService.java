package com.example.withu.safety;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.CountDownTimer;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.withu.R;
import com.example.withu.UI.activity_fragment.MainActivityFragment;

import java.util.Locale;

public class SafetyTimerService extends Service {

    public static final String ACTION_START = "com.example.withu.safety.ACTION_START";
    public static final String ACTION_STOP = "com.example.withu.safety.ACTION_STOP";

    private static final String ONGOING_CHANNEL_ID = "withu_timer_ongoing";
    private static final int ONGOING_NOTIFICATION_ID = 502;

    private CountDownTimer countDownTimer;

    public static void startTimerService(Context context) {
        Intent intent = new Intent(context, SafetyTimerService.class);
        intent.setAction(ACTION_START);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    public static void stopTimerService(Context context) {
        Intent intent = new Intent(context, SafetyTimerService.class);
        intent.setAction(ACTION_STOP);
        context.startService(intent);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            cancelCountdown();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }

        createOngoingChannel();

        SharedPreferences prefs = getSharedPreferences("WithUPrefs", MODE_PRIVATE);
        long endTime = prefs.getLong("arrival_end_time", 0L);
        String destination = prefs.getString("arrival_destination", getString(R.string.default_destination));
        long remainingMs = endTime - System.currentTimeMillis();

        if (endTime <= 0L || remainingMs <= 0L) {
            if (endTime > 0L) {
                triggerAlertNotification(destination);
                prefs.edit().putBoolean("arrival_timer_due", true).apply();
            }
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }

        Notification initialNotif = buildOngoingNotification(destination, remainingMs);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(ONGOING_NOTIFICATION_ID, initialNotif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(ONGOING_NOTIFICATION_ID, initialNotif);
        }

        startCountdown(remainingMs, destination);
        return START_STICKY;
    }

    private void startCountdown(long remainingMs, String destination) {
        cancelCountdown();
        countDownTimer = new CountDownTimer(remainingMs, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ActivityCompat.checkSelfPermission(SafetyTimerService.this, Manifest.permission.POST_NOTIFICATIONS)
                                != PackageManager.PERMISSION_GRANTED) {
                    return;
                }
                NotificationManagerCompat.from(SafetyTimerService.this)
                        .notify(ONGOING_NOTIFICATION_ID, buildOngoingNotification(destination, millisUntilFinished));
            }

            @Override
            public void onFinish() {
                SharedPreferences prefs = getSharedPreferences("WithUPrefs", MODE_PRIVATE);
                prefs.edit().putBoolean("arrival_timer_due", true).apply();
                triggerAlertNotification(destination);
                stopForeground(STOP_FOREGROUND_REMOVE);
                stopSelf();
            }
        }.start();
    }

    private Notification buildOngoingNotification(String destination, long remainingMs) {
        long totalSec = Math.max(0L, remainingMs / 1000L);
        long mins = totalSec / 60L;
        long secs = totalSec % 60L;
        String timeStr = String.format(Locale.getDefault(), "%02d:%02d", mins, secs);

        Intent openIntent = new Intent(this, MainActivityFragment.class);
        openIntent.putExtra("open_tab", "safe");
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                ONGOING_NOTIFICATION_ID,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        return new NotificationCompat.Builder(this, ONGOING_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Safety Check-in Timer • " + timeStr)
                .setContentText("Heading to " + destination + " • Tap to mark yourself safe")
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(pendingIntent)
                .build();
    }

    private void triggerAlertNotification(String destination) {
        SafetyReminderReceiver.createNotificationChannel(this);

        Intent openIntent = new Intent(this, MainActivityFragment.class);
        openIntent.putExtra("open_tab", "safe");
        openIntent.putExtra(SafetyReminderReceiver.EXTRA_DESTINATION, destination);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                SafetyReminderReceiver.NOTIFICATION_ID,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, SafetyReminderReceiver.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(getString(R.string.notif_arrival_title, destination))
                .setContentText(getString(R.string.notif_arrival_body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        NotificationManagerCompat.from(this).notify(SafetyReminderReceiver.NOTIFICATION_ID, builder.build());
    }

    private void createOngoingChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    ONGOING_CHANNEL_ID,
                    "Active Safety Timer",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Shows live countdown while your safety check-in timer is running");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private void cancelCountdown() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }
    }

    @Override
    public void onDestroy() {
        cancelCountdown();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}