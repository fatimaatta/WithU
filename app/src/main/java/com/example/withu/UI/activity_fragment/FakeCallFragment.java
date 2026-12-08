package com.example.withu.UI.activity_fragment;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.cardview.widget.CardView;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import com.example.withu.R;
import com.example.withu.fakecall.IncomingCallActivity;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;

public class FakeCallFragment extends Fragment {

    private EditText etCallerName;
    private RadioGroup rgDelayOptions;
    private TextView tvScheduleStatus;
    private AppCompatButton btnStartFakeCall, btnCancelScheduledCall;
    private CountDownTimer delayTimer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_fake_call, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        etCallerName = view.findViewById(R.id.etCallerName);
        rgDelayOptions = view.findViewById(R.id.rgDelayOptions);
        tvScheduleStatus = view.findViewById(R.id.tvScheduleStatus);
        btnStartFakeCall = view.findViewById(R.id.btnStartFakeCall);
        btnCancelScheduledCall = view.findViewById(R.id.btnCancelScheduledCall);

        view.findViewById(R.id.chipAmmi).setOnClickListener(v -> etCallerName.setText(R.string.preset_ammi));
        view.findViewById(R.id.chipBhai).setOnClickListener(v -> etCallerName.setText(R.string.preset_bhai));
        view.findViewById(R.id.chipHome).setOnClickListener(v -> etCallerName.setText(R.string.preset_home));

        btnStartFakeCall.setOnClickListener(v -> triggerFakeCall());
        btnCancelScheduledCall.setOnClickListener(v -> cancelScheduledCall());
    }

    private void triggerFakeCall() {
        String callerName = etCallerName.getText().toString().trim();
        if (TextUtils.isEmpty(callerName)) {
            etCallerName.setError(getString(R.string.err_caller_name_required));
            return;
        }

        int delaySeconds = getSelectedDelaySeconds();
        if (delaySeconds == 0) {
            launchIncomingCall(callerName);
            return;
        }

        cancelExistingTimer();
        btnStartFakeCall.setEnabled(false);
        btnCancelScheduledCall.setVisibility(View.VISIBLE);
        tvScheduleStatus.setVisibility(View.VISIBLE);

        delayTimer = new CountDownTimer(delaySeconds * 1000L, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                if (!isAdded()) return;
                int secLeft = (int) Math.ceil(millisUntilFinished / 1000.0);
                tvScheduleStatus.setText(
                        getString(R.string.msg_call_scheduled_format, callerName, secLeft));
            }

            @Override
            public void onFinish() {
                if (!isAdded()) return;
                resetScheduleUi();
                launchIncomingCall(callerName);
            }
        }.start();
    }

    private int getSelectedDelaySeconds() {
        int checkedId = rgDelayOptions.getCheckedRadioButtonId();
        if (checkedId == R.id.rbDelay5s) return 5;
        if (checkedId == R.id.rbDelay15s) return 15;
        if (checkedId == R.id.rbDelay30s) return 30;
        return 0;
    }

    private void launchIncomingCall(String callerName) {
        Intent intent = new Intent(requireContext(), IncomingCallActivity.class);
        intent.putExtra(IncomingCallActivity.EXTRA_CALLER_NAME, callerName);
        startActivity(intent);
    }

    private void cancelScheduledCall() {
        cancelExistingTimer();
        resetScheduleUi();
        Toast.makeText(getContext(), R.string.msg_call_cancelled, Toast.LENGTH_SHORT).show();
    }

    private void resetScheduleUi() {
        btnStartFakeCall.setEnabled(true);
        btnCancelScheduledCall.setVisibility(View.GONE);
        tvScheduleStatus.setVisibility(View.GONE);
    }

    private void cancelExistingTimer() {
        if (delayTimer != null) {
            delayTimer.cancel();
            delayTimer = null;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        cancelExistingTimer();
    }

    public static class SosRecordingsFragment extends Fragment {

        private LinearLayout listContainer;
        private MediaPlayer mediaPlayer;
        private String currentlyPlayingPath = null;

        @Nullable
        @Override
        public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                                 @Nullable Bundle savedInstanceState) {
            ScrollView scrollView = new ScrollView(requireContext());
            scrollView.setFillViewport(true);
            scrollView.setBackgroundColor(Color.parseColor("#FFF8F9"));

            listContainer = new LinearLayout(requireContext());
            listContainer.setOrientation(LinearLayout.VERTICAL);
            int pad = dp(16);
            listContainer.setPadding(pad, pad, pad, pad);

            scrollView.addView(listContainer);
            return scrollView;
        }

        @Override
        public void onResume() {
            super.onResume();
            loadRecordings();
        }

        @Override
        public void onPause() {
            super.onPause();
            stopPlayback();
        }

        private void loadRecordings() {
            listContainer.removeAllViews();

            TextView header = new TextView(requireContext());
            header.setText("Saved SOS Audio Evidence");
            header.setTextSize(18f);
            header.setTypeface(null, Typeface.BOLD);
            header.setTextColor(Color.parseColor("#212121"));
            header.setPadding(0, 0, 0, dp(12));
            listContainer.addView(header);

            File dir = new File(requireContext().getExternalFilesDir(null), "SOS_Recordings");
            File[] files = dir.exists() ? dir.listFiles((d, name) -> name.endsWith(".m4a")) : null;

            if (files == null || files.length == 0) {
                TextView empty = new TextView(requireContext());
                empty.setText("No SOS audio recordings saved yet.\nTrigger an SOS alert (with Microphone permission allowed) and tap STOP to save evidence here.");
                empty.setTextSize(14f);
                empty.setTextColor(Color.parseColor("#666666"));
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(dp(16), dp(48), dp(16), dp(16));
                listContainer.addView(empty);
                return;
            }

            // Show newest recordings first
            Arrays.sort(files, Collections.reverseOrder());

            SimpleDateFormat dateFmt = new SimpleDateFormat("dd MMM yyyy • hh:mm:ss a", Locale.US);

            for (File file : files) {
                CardView card = new CardView(requireContext());
                LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cardParams.setMargins(0, 0, 0, dp(12));
                card.setLayoutParams(cardParams);
                card.setRadius(dp(12));
                card.setCardElevation(dp(3));
                card.setCardBackgroundColor(Color.WHITE);

                LinearLayout inner = new LinearLayout(requireContext());
                inner.setOrientation(LinearLayout.VERTICAL);
                inner.setPadding(dp(14), dp(14), dp(14), dp(14));

                TextView tvTitle = new TextView(requireContext());
                tvTitle.setText(file.getName());
                tvTitle.setTextSize(15f);
                tvTitle.setTypeface(null, Typeface.BOLD);
                tvTitle.setTextColor(Color.parseColor("#B71C1C"));
                inner.addView(tvTitle);

                long kb = Math.max(1, file.length() / 1024);
                TextView tvMeta = new TextView(requireContext());
                tvMeta.setText(dateFmt.format(new Date(file.lastModified())) + "  •  " + kb + " KB");
                tvMeta.setTextSize(12f);
                tvMeta.setTextColor(Color.parseColor("#616161"));
                tvMeta.setPadding(0, dp(4), 0, dp(10));
                inner.addView(tvMeta);

                LinearLayout btnRow = new LinearLayout(requireContext());
                btnRow.setOrientation(LinearLayout.HORIZONTAL);

                Button btnPlay = new Button(requireContext());
                boolean isThisPlaying = file.getAbsolutePath().equals(currentlyPlayingPath);
                btnPlay.setText(isThisPlaying ? "Stop" : "Play");
                btnPlay.setOnClickListener(v -> togglePlay(file));
                btnRow.addView(btnPlay);

                Button btnShare = new Button(requireContext());
                btnShare.setText("Share");
                btnShare.setOnClickListener(v -> shareFile(file));
                btnRow.addView(btnShare);

                Button btnDelete = new Button(requireContext());
                btnDelete.setText("Delete");
                btnDelete.setOnClickListener(v -> {
                    if (file.getAbsolutePath().equals(currentlyPlayingPath)) {
                        stopPlayback();
                    }
                    if (file.delete()) {
                        Toast.makeText(getContext(), "Recording deleted", Toast.LENGTH_SHORT).show();
                        loadRecordings();
                    }
                });
                btnRow.addView(btnDelete);

                inner.addView(btnRow);
                card.addView(inner);
                listContainer.addView(card);
            }
        }

        private void togglePlay(File file) {
            if (file.getAbsolutePath().equals(currentlyPlayingPath)) {
                stopPlayback();
                loadRecordings();
                return;
            }
            stopPlayback();
            try {
                mediaPlayer = new MediaPlayer();
                mediaPlayer.setDataSource(file.getAbsolutePath());
                mediaPlayer.prepare();
                mediaPlayer.start();
                currentlyPlayingPath = file.getAbsolutePath();
                mediaPlayer.setOnCompletionListener(mp -> {
                    stopPlayback();
                    if (isAdded()) loadRecordings();
                });
                loadRecordings();
            } catch (Exception e) {
                Toast.makeText(getContext(), "Unable to play audio", Toast.LENGTH_SHORT).show();
                stopPlayback();
            }
        }

        private void stopPlayback() {
            if (mediaPlayer != null) {
                try {
                    mediaPlayer.stop();
                    mediaPlayer.release();
                } catch (Exception ignored) {
                }
                mediaPlayer = null;
            }
            currentlyPlayingPath = null;
        }

        private void shareFile(File file) {
            try {
                Uri uri = FileProvider.getUriForFile(
                        requireContext(),
                        requireContext().getPackageName() + ".fileprovider",
                        file
                );
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("audio/mp4");
                shareIntent.putExtra(Intent.EXTRA_STREAM, uri);
                shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(shareIntent, "Share SOS Audio Evidence"));
            } catch (Exception e) {
                Toast.makeText(getContext(), "Share failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }

        private int dp(int value) {
            return Math.round(value * getResources().getDisplayMetrics().density);
        }
    }
}