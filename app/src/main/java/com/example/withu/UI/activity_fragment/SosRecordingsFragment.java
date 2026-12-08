package com.example.withu.UI.activity_fragment;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;

public class SosRecordingsFragment extends Fragment {

    private LinearLayout listContainer;
    private MediaPlayer mediaPlayer;
    private String currentlyPlayingPath = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        ScrollView scrollView = new ScrollView(requireContext());
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(Color.parseColor("#FAF3F4"));

        listContainer = new LinearLayout(requireContext());
        listContainer.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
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

        // Top Header Row with Back button
        LinearLayout topRow = new LinearLayout(requireContext());
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setPadding(0, 0, 0, dp(14));

        TextView btnBack = makePillButton("← Back", Color.parseColor("#F5E1E4"), Color.parseColor("#8E2430"));
        btnBack.setOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
        topRow.addView(btnBack);

        TextView header = new TextView(requireContext());
        header.setText("Saved Audio Recordings");
        header.setTextSize(18f);
        header.setTypeface(null, Typeface.BOLD);
        header.setTextColor(Color.parseColor("#2B1A1D"));
        header.setPadding(dp(12), 0, 0, 0);
        topRow.addView(header);

        listContainer.addView(topRow);

        File dir = new File(requireContext().getExternalFilesDir(null), "SOS_Recordings");
        File[] files = dir.exists() ? dir.listFiles((d, name) -> name.endsWith(".m4a")) : null;

        if (files == null || files.length == 0) {
            TextView empty = new TextView(requireContext());
            empty.setText("No saved audio recordings yet.\nTrigger SOS or use Discreet Audio Recording in Settings to save clips here.");
            empty.setTextSize(14f);
            empty.setTextColor(Color.parseColor("#6E5A5E"));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(48), dp(16), dp(16));
            listContainer.addView(empty);
            return;
        }

        Arrays.sort(files, Collections.reverseOrder());
        SimpleDateFormat dateFmt = new SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.US);

        for (File file : files) {
            CardView card = new CardView(requireContext());
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardParams.setMargins(0, 0, 0, dp(12));
            card.setLayoutParams(cardParams);
            card.setRadius(dp(16));
            card.setCardElevation(dp(2));
            card.setCardBackgroundColor(Color.WHITE);

            LinearLayout inner = new LinearLayout(requireContext());
            inner.setOrientation(LinearLayout.VERTICAL);
            inner.setPadding(dp(16), dp(16), dp(16), dp(16));

            boolean isManual = file.getName().startsWith("Manual_");
            TextView tvBadge = new TextView(requireContext());
            tvBadge.setText(isManual ? "DISCREET VOICE CLIP" : "SOS EMERGENCY CLIP");
            tvBadge.setTextSize(11f);
            tvBadge.setTypeface(null, Typeface.BOLD);
            tvBadge.setTextColor(isManual ? Color.parseColor("#5D4037") : Color.parseColor("#8E2430"));
            inner.addView(tvBadge);

            TextView tvTitle = new TextView(requireContext());
            tvTitle.setText(file.getName());
            tvTitle.setTextSize(15f);
            tvTitle.setTypeface(null, Typeface.BOLD);
            tvTitle.setTextColor(Color.parseColor("#2B1A1D"));
            tvTitle.setPadding(0, dp(4), 0, 0);
            inner.addView(tvTitle);

            long kb = Math.max(1, file.length() / 1024);
            TextView tvMeta = new TextView(requireContext());
            tvMeta.setText(dateFmt.format(new Date(file.lastModified())) + "  •  " + kb + " KB");
            tvMeta.setTextSize(12f);
            tvMeta.setTextColor(Color.parseColor("#6E5A5E"));
            tvMeta.setPadding(0, dp(3), 0, dp(12));
            inner.addView(tvMeta);

            LinearLayout btnRow = new LinearLayout(requireContext());
            btnRow.setOrientation(LinearLayout.HORIZONTAL);

            boolean isThisPlaying = file.getAbsolutePath().equals(currentlyPlayingPath);
            TextView btnPlay = makePillButton(
                    isThisPlaying ? "■ Stop" : "▶ Play",
                    Color.parseColor("#8E2430"),
                    Color.WHITE
            );
            btnPlay.setOnClickListener(v -> togglePlay(file));
            btnRow.addView(btnPlay);

            TextView btnShare = makePillButton(
                    "Share",
                    Color.parseColor("#F5E1E4"),
                    Color.parseColor("#8E2430")
            );
            LinearLayout.LayoutParams shareParams = (LinearLayout.LayoutParams) btnShare.getLayoutParams();
            shareParams.setMarginStart(dp(8));
            btnShare.setOnClickListener(v -> shareFile(file));
            btnRow.addView(btnShare);

            TextView btnDelete = makePillButton(
                    "Delete",
                    Color.parseColor("#EEEEEE"),
                    Color.parseColor("#424242")
            );
            LinearLayout.LayoutParams delParams = (LinearLayout.LayoutParams) btnDelete.getLayoutParams();
            delParams.setMarginStart(dp(8));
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

    private TextView makePillButton(String text, int bgColor, int textColor) {
        TextView btn = new TextView(requireContext());
        btn.setText(text);
        btn.setTextColor(textColor);
        btn.setTextSize(13f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(16), dp(8), dp(16), dp(8));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(20));
        btn.setBackground(bg);

        btn.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        return btn;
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
            startActivity(Intent.createChooser(shareIntent, "Share Audio Recording"));
        } catch (Exception e) {
            Toast.makeText(getContext(), "Share failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}