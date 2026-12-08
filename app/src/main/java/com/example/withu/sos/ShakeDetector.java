package com.example.withu.sos;

import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

public class ShakeDetector implements SensorEventListener {

    // ~2.7g filters out normal walking or pocket movement while catching intentional shakes
    private static final float SHAKE_THRESHOLD_GRAVITY = 2.7f;
    private static final int SHAKE_SLOP_TIME_MS = 500;
    private static final int SHAKE_COUNT_RESET_TIME_MS = 2500;
    private static final int REQUIRED_SHAKES = 3;

    public interface OnShakeTriggeredListener {
        void onShakeTriggered();
    }

    private final SensorManager sensorManager;
    private final Sensor accelerometer;
    private final SharedPreferences prefs;
    private final OnShakeTriggeredListener listener;

    private long shakeTimestamp = 0;
    private int shakeCount = 0;

    public ShakeDetector(Context context, OnShakeTriggeredListener listener) {
        this.sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        this.accelerometer = sensorManager != null
                ? sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                : null;
        this.prefs = context.getSharedPreferences("WithUPrefs", Context.MODE_PRIVATE);
        this.listener = listener;
    }

    public void start() {
        if (sensorManager != null && accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
        }
    }

    public void stop() {
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_ACCELEROMETER) return;

        // Respect the Shake-to-SOS toggle in HomeFragment and SettingsFragment
        boolean isShakeEnabled = prefs.getBoolean("shake_sos_enabled", true);
        if (!isShakeEnabled) {
            shakeCount = 0;
            return;
        }

        float gX = event.values[0] / SensorManager.GRAVITY_EARTH;
        float gY = event.values[1] / SensorManager.GRAVITY_EARTH;
        float gZ = event.values[2] / SensorManager.GRAVITY_EARTH;

        float gForce = (float) Math.sqrt(gX * gX + gY * gY + gZ * gZ);

        if (gForce > SHAKE_THRESHOLD_GRAVITY) {
            long now = System.currentTimeMillis();

            // Ignore micro-bounces within 500ms
            if (shakeTimestamp + SHAKE_SLOP_TIME_MS > now) {
                return;
            }

            // Reset counter if more than 2.5s passed between shakes
            if (shakeTimestamp + SHAKE_COUNT_RESET_TIME_MS < now) {
                shakeCount = 0;
            }

            shakeTimestamp = now;
            shakeCount++;

            if (shakeCount >= REQUIRED_SHAKES) {
                shakeCount = 0;
                if (listener != null) {
                    listener.onShakeTriggered();
                }
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }
}