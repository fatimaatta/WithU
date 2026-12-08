package com.example.withu.fakecall;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.content.ContextCompat;

import com.example.withu.R;

import java.util.Locale;

public class IncomingCallActivity extends AppCompatActivity {

    public static final String EXTRA_CALLER_NAME = "extra_caller_name";

    private TextView tvCallStatus, tvCallSubLabel;
    private ConstraintLayout incomingActionsContainer, activeCallControlsGrid;
    private LinearLayout btnEndActiveCall;
    private ImageView ivCtrlMute, ivCtrlSpeaker, ivCtrlHold;

    private boolean isMuted = false;
    private boolean isSpeakerOn = false;
    private boolean isOnHold = false;

    private Ringtone ringtone;
    private Vibrator vibrator;
    private MediaPlayer voicePlayer;
    private AudioManager audioManager;

    private final Handler callTimerHandler = new Handler(Looper.getMainLooper());
    private int secondsElapsed = 0;

    private final Runnable callTimerRunnable = new Runnable() {
        @Override
        public void run() {
            secondsElapsed++;
            int mins = secondsElapsed / 60;
            int secs = secondsElapsed % 60;
            tvCallStatus.setText(String.format(Locale.getDefault(), "%02d:%02d", mins, secs));
            callTimerHandler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_incoming_call);

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        tvCallStatus = findViewById(R.id.tvCallStatus);
        tvCallSubLabel = findViewById(R.id.tvCallSubLabel);
        TextView tvCallerInitial = findViewById(R.id.tvCallerInitial);
        TextView tvIncomingCallerName = findViewById(R.id.tvIncomingCallerName);

        incomingActionsContainer = findViewById(R.id.incomingActionsContainer);
        activeCallControlsGrid = findViewById(R.id.activeCallControlsGrid);
        btnEndActiveCall = findViewById(R.id.btnEndActiveCall);

        ivCtrlMute = findViewById(R.id.ivCtrlMute);
        ivCtrlSpeaker = findViewById(R.id.ivCtrlSpeaker);
        ivCtrlHold = findViewById(R.id.ivCtrlHold);

        LinearLayout btnDeclineCall = findViewById(R.id.btnDeclineCall);
        LinearLayout btnAnswerCall = findViewById(R.id.btnAnswerCall);
        LinearLayout btnCtrlMute = findViewById(R.id.btnCtrlMute);
        LinearLayout btnCtrlSpeaker = findViewById(R.id.btnCtrlSpeaker);
        LinearLayout btnCtrlHold = findViewById(R.id.btnCtrlHold);

        String callerName = getIntent().getStringExtra(EXTRA_CALLER_NAME);
        if (callerName == null || callerName.trim().isEmpty()) {
            callerName = getString(R.string.default_caller_name);
        }
        tvIncomingCallerName.setText(callerName);
        tvCallerInitial.setText(callerName.trim().substring(0, 1).toUpperCase(Locale.getDefault()));

        startRingingAndVibrating();

        btnDeclineCall.setOnClickListener(v -> endCallAndExit());
        btnAnswerCall.setOnClickListener(v -> answerCall());
        btnEndActiveCall.setOnClickListener(v -> endCallAndExit());

        btnCtrlMute.setOnClickListener(v -> {
            isMuted = !isMuted;
            updateControlToggleUi(ivCtrlMute, isMuted);
        });

        btnCtrlSpeaker.setOnClickListener(v -> {
            isSpeakerOn = !isSpeakerOn;
            updateControlToggleUi(ivCtrlSpeaker, isSpeakerOn);
            if (audioManager != null) {
                audioManager.setSpeakerphoneOn(isSpeakerOn);
            }
        });

        btnCtrlHold.setOnClickListener(v -> {
            isOnHold = !isOnHold;
            updateControlToggleUi(ivCtrlHold, isOnHold);
        });
    }

    private void updateControlToggleUi(ImageView iconView, boolean isActive) {
        if (isActive) {
            iconView.setBackgroundResource(R.drawable.bg_call_ctrl_active);
            iconView.setColorFilter(ContextCompat.getColor(this, R.color.withu_ink));
        } else {
            iconView.setBackgroundResource(R.drawable.bg_call_ctrl_normal);
            iconView.setColorFilter(ContextCompat.getColor(this, R.color.white));
        }
    }

    private void startRingingAndVibrating() {
        try {
            Uri ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            ringtone = RingtoneManager.getRingtone(getApplicationContext(), ringtoneUri);
            if (ringtone != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ringtone.setLooping(true);
                }
                ringtone.play();
            }
        } catch (Exception ignored) {
        }

        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (vibrator != null && vibrator.hasVibrator()) {
            long[] pattern = {0, 800, 800};
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
            } else {
                vibrator.vibrate(pattern, 0);
            }
        }
    }

    private void stopRingingAndVibrating() {
        if (ringtone != null && ringtone.isPlaying()) {
            ringtone.stop();
        }
        if (vibrator != null) {
            vibrator.cancel();
        }
    }

    private void answerCall() {
        stopRingingAndVibrating();
        incomingActionsContainer.setVisibility(View.GONE);
        activeCallControlsGrid.setVisibility(View.VISIBLE);
        btnEndActiveCall.setVisibility(View.VISIBLE);

        tvCallSubLabel.setText(R.string.call_carrier_label);
        secondsElapsed = 0;
        tvCallStatus.setText(R.string.initial_call_timer);
        callTimerHandler.postDelayed(callTimerRunnable, 1000);

        playFakeCallVoice();
    }

    private void playFakeCallVoice() {
        int audioResId = getResources().getIdentifier("fake_call_voice", "raw", getPackageName());
        if (audioResId != 0) {
            voicePlayer = MediaPlayer.create(this, audioResId);
            if (voicePlayer != null) {
                voicePlayer.setOnCompletionListener(mp -> endCallAndExit());
                voicePlayer.start();
            }
        }
    }

    private void endCallAndExit() {
        stopRingingAndVibrating();
        callTimerHandler.removeCallbacks(callTimerRunnable);
        if (audioManager != null && isSpeakerOn) {
            audioManager.setSpeakerphoneOn(false);
        }
        if (voicePlayer != null) {
            if (voicePlayer.isPlaying()) {
                voicePlayer.stop();
            }
            voicePlayer.release();
            voicePlayer = null;
        }
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopRingingAndVibrating();
        callTimerHandler.removeCallbacks(callTimerRunnable);
        if (audioManager != null && isSpeakerOn) {
            audioManager.setSpeakerphoneOn(false);
        }
        if (voicePlayer != null) {
            voicePlayer.release();
            voicePlayer = null;
        }
    }
}