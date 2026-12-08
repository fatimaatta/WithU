package com.example.withu.UI.activity_fragment;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.fragment.app.Fragment;

import com.example.withu.R;
import com.example.withu.fakecall.IncomingCallActivity;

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
}