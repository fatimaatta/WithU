package com.example.withu.safety;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.withu.R;
import com.example.withu.UI.activity_fragment.MainActivityFragment;

public class SafetyReminderReceiver extends BroadcastReceiver {

    public static final String CHANNEL_ID = "withu_arrival_reminders";
    public static final int NOTIFICATION_ID = 501;
    public static final String EXTRA_DESTINATION = "extra_destination";

    @Override
    public void onReceive(Context context, Intent intent) {
        String destination = intent.getStringExtra(EXTRA_DESTINATION);
        if (destination == null || destination.trim().isEmpty()) {
            destination = context.getString(R.string.default_destination);
        }

        SharedPreferences prefs = context.getSharedPreferences("WithUPrefs", Context.MODE_PRIVATE);
        prefs.edit().putBoolean("arrival_timer_due", true).apply();

        createNotificationChannel(context);

        Intent openIntent = new Intent(context, MainActivityFragment.class);
        openIntent.putExtra("open_tab", "safe");
        openIntent.putExtra(EXTRA_DESTINATION, destination);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(context.getString(R.string.notif_arrival_title, destination))
                .setContentText(context.getString(R.string.notif_arrival_body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build());
    }

    public static void createNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notif_channel_safety_name),
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription(context.getString(R.string.notif_channel_safety_desc));
            channel.enableVibration(true);
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }
}