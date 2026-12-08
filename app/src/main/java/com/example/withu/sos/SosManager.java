package com.example.withu.sos;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.telephony.SmsManager;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.example.withu.R;
import com.example.withu.contacts.AppDatabase;
import com.example.withu.contacts.ContactEntity;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SosManager {

    private static SosManager instance;

    private final Context appContext;
    private final FusedLocationProviderClient fusedLocationClient;
    private final SharedPreferences prefs;
    private final EmergencyAudioRecorder audioRecorder;

    private LocationCallback liveLocationCallback;
    private boolean isSosActive = false;

    private SosManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.fusedLocationClient = LocationServices.getFusedLocationProviderClient(appContext);
        this.prefs = appContext.getSharedPreferences("WithUPrefs", Context.MODE_PRIVATE);
        this.audioRecorder = new EmergencyAudioRecorder(appContext);
        this.isSosActive = prefs.getBoolean("is_sos_active", false);
    }

    public static synchronized SosManager getInstance(Context context) {
        if (instance == null) {
            instance = new SosManager(context);
        }
        return instance;
    }

    public boolean isSosActive() {
        return isSosActive;
    }
    public boolean isManualRecordingActive() {
        return audioRecorder != null && audioRecorder.isRecording() && audioRecorder.isManualMode();
    }

    public void startManualRecording() {
        if (audioRecorder != null && !audioRecorder.isRecording()) {
            audioRecorder.startManualRecording();
        }
    }

    public void stopManualRecording() {
        if (audioRecorder != null && audioRecorder.isManualMode()) {
            audioRecorder.stopRecording();
        }
    }
    public boolean isAudioRecording() {
        return audioRecorder != null && audioRecorder.isRecording();
    }

    public String getTrackId() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            return user.getUid();
        }
        return "withu_guest_user";
    }

    public void triggerSos(Context activityContext) {
        String trackId = getTrackId();
        isSosActive = true;
        prefs.edit().putBoolean("is_sos_active", true).apply();

        vibrateConfirmation();
        audioRecorder.startRecording();
        startLiveFirebaseTracking(trackId);
        dispatchSosSmsToTrustedContacts(activityContext, trackId);

        Toast.makeText(appContext, R.string.msg_sos_triggered, Toast.LENGTH_LONG).show();
    }

    public void stopSos() {
        isSosActive = false;
        prefs.edit().putBoolean("is_sos_active", false).apply();

        if (liveLocationCallback != null) {
            fusedLocationClient.removeLocationUpdates(liveLocationCallback);
            liveLocationCallback = null;
        }

        audioRecorder.stopRecording();

        Toast.makeText(appContext, R.string.msg_sos_stopped, Toast.LENGTH_SHORT).show();
    }

    @SuppressLint("MissingPermission")
    public void resumeTrackingIfActive() {
        if (isSosActive && liveLocationCallback == null) {
            startLiveFirebaseTracking(getTrackId());
        }
    }

    @SuppressLint("MissingPermission")
    private void startLiveFirebaseTracking(String trackId) {
        boolean hasFine = ContextCompat.checkSelfPermission(appContext,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean hasCoarse = ContextCompat.checkSelfPermission(appContext,
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if (!hasFine && !hasCoarse) {
            return;
        }

        DatabaseReference liveAlertRef = FirebaseDatabase.getInstance()
                .getReference("live_alerts")
                .child(trackId);

        fusedLocationClient.getLastLocation().addOnSuccessListener(location -> {
            if (location != null) {
                pushLocationToFirebase(liveAlertRef, location);
            }
        });

        LocationRequest locationRequest = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
                .setMinUpdateIntervalMillis(2000L)
                .build();

        if (liveLocationCallback != null) {
            fusedLocationClient.removeLocationUpdates(liveLocationCallback);
        }

        liveLocationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                Location latest = locationResult.getLastLocation();
                if (latest != null && isSosActive) {
                    pushLocationToFirebase(liveAlertRef, latest);
                }
            }
        };

        fusedLocationClient.requestLocationUpdates(
                locationRequest,
                liveLocationCallback,
                Looper.getMainLooper()
        );
    }

    private void pushLocationToFirebase(DatabaseReference ref, Location location) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("latitude", location.getLatitude());
        payload.put("longitude", location.getLongitude());
        payload.put("timestamp", System.currentTimeMillis());
        ref.setValue(payload);
    }

    @SuppressLint("MissingPermission")
    private void dispatchSosSmsToTrustedContacts(Context activityContext, String trackId) {
        List<ContactEntity> contacts = AppDatabase.getInstance(appContext).contactDao().getAllContacts();
        if (contacts.isEmpty()) {
            Toast.makeText(appContext, R.string.msg_sos_no_contacts, Toast.LENGTH_LONG).show();
            return;
        }

        boolean hasLoc = ContextCompat.checkSelfPermission(appContext,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(appContext,
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if (hasLoc) {
            fusedLocationClient.getLastLocation()
                    .addOnSuccessListener(loc -> sendSmsNow(activityContext, contacts, trackId, loc))
                    .addOnFailureListener(e -> sendSmsNow(activityContext, contacts, trackId, null));
        } else {
            sendSmsNow(activityContext, contacts, trackId, null);
        }
    }

    private void sendSmsNow(Context activityContext, List<ContactEntity> contacts,
                            String trackId, Location loc) {
        StringBuilder msgBuilder = new StringBuilder();
        msgBuilder.append("EMERGENCY! I need help.\n");
        msgBuilder.append("Live Map: https://farwak05.github.io/LiveMapWeb/?id=").append(trackId);
        if (loc != null) {
            msgBuilder.append(String.format(Locale.US, "\nGPS Pin: https://maps.google.com/?q=%.6f,%.6f",
                    loc.getLatitude(), loc.getLongitude()));
        }
        String sosMessage = msgBuilder.toString();

        boolean hasSmsPermission = ContextCompat.checkSelfPermission(appContext,
                Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED;

        if (hasSmsPermission) {
            try {
                SmsManager smsManager = appContext.getSystemService(SmsManager.class);
                if (smsManager == null) {
                    smsManager = SmsManager.getDefault();
                }
                ArrayList<String> parts = smsManager.divideMessage(sosMessage);
                for (ContactEntity contact : contacts) {
                    smsManager.sendMultipartTextMessage(contact.phone, null, parts, null, null);
                }
                return;
            } catch (Exception e) {
                Toast.makeText(appContext, "SMS Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }

        // Fallback if SEND_SMS is denied or unavailable
        StringBuilder recipients = new StringBuilder();
        for (int i = 0; i < contacts.size(); i++) {
            if (i > 0) recipients.append(";");
            recipients.append(contacts.get(i).phone);
        }
        Intent smsIntent = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + recipients));
        smsIntent.putExtra("sms_body", sosMessage);
        smsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        activityContext.startActivity(smsIntent);
    }

    private void vibrateConfirmation() {
        Vibrator vibrator = (Vibrator) appContext.getSystemService(Context.VIBRATOR_SERVICE);
        if (vibrator != null && vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vibrator.vibrate(500);
            }
        }
    }
}