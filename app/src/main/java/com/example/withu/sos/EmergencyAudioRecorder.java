package com.example.withu.sos;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.MediaRecorder;
import android.os.Build;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.example.withu.R;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class EmergencyAudioRecorder {

    private final Context appContext;
    private MediaRecorder mediaRecorder;
    private boolean isRecording = false;
    private boolean isManualMode = false;
    private String currentFilePath = null;

    public EmergencyAudioRecorder(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public boolean isRecording() {
        return isRecording;
    }

    public boolean isManualMode() {
        return isManualMode;
    }

    public String getLastRecordedFilePath() {
        return currentFilePath;
    }

    // Called automatically when SOS or Shake-to-SOS activates
    public void startRecording() {
        startRecordingInternal(false);
    }

    // Called when user manually starts recording without SOS
    public void startManualRecording() {
        startRecordingInternal(true);
    }

    private void startRecordingInternal(boolean manual) {
        if (isRecording) return;

        boolean hasMicPermission = ContextCompat.checkSelfPermission(appContext,
                Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        if (!hasMicPermission) {
            return;
        }

        try {
            File recordingsDir = new File(appContext.getExternalFilesDir(null), "SOS_Recordings");
            if (!recordingsDir.exists()) {
                recordingsDir.mkdirs();
            }

            String prefix = manual ? "Manual_Audio_" : "SOS_Audio_";
            String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            File outputFile = new File(recordingsDir, prefix + timestamp + ".m4a");
            currentFilePath = outputFile.getAbsolutePath();

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                mediaRecorder = new MediaRecorder(appContext);
            } else {
                mediaRecorder = new MediaRecorder();
            }

            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            mediaRecorder.setAudioEncodingBitRate(96000);
            mediaRecorder.setAudioSamplingRate(44100);
            mediaRecorder.setOutputFile(currentFilePath);

            mediaRecorder.prepare();
            mediaRecorder.start();
            isRecording = true;
            isManualMode = manual;

            Toast.makeText(appContext,
                    manual ? "Discreet audio recording started" : appContext.getString(R.string.msg_audio_recording_started),
                    Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            releaseRecorder();
        }
    }

    public void stopRecording() {
        if (!isRecording) return;
        try {
            mediaRecorder.stop();
            Toast.makeText(appContext, "Recording saved inside WithU", Toast.LENGTH_SHORT).show();
        } catch (Exception ignored) {
        } finally {
            releaseRecorder();
        }
    }

    private void releaseRecorder() {
        if (mediaRecorder != null) {
            try {
                mediaRecorder.reset();
                mediaRecorder.release();
            } catch (Exception ignored) {
            }
            mediaRecorder = null;
        }
        isRecording = false;
        isManualMode = false;
    }
}