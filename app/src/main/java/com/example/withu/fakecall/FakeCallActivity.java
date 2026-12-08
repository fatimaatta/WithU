package com.example.withu.fakecall;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;

import com.example.withu.R;

public class FakeCallActivity extends AppCompatActivity {

    private EditText etCallerName;
    private RadioGroup rgDelayOptions;
    private TextView tvScheduleStatus;
    private AppCompatButton btnStartFakeCall, btnCancelScheduledCall;
    private CountDownTimer delayTimer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fake_call);

        TextView tvBackFakeCall = findViewById(R.id.tvBackFakeCall);
        etCallerName = findViewById(R.id.etCallerName);
        rgDelayOptions = findViewById(R.id.rgDelayOptions);
        tvScheduleStatus = findViewById(R.id.tvScheduleStatus);
        btnStartFakeCall = findViewById(R.id.btnStartFakeCall);
        btnCancelScheduledCall = findViewById(R.id.btnCancelScheduledCall);

        TextView chipAmmi = findViewById(R.id.chipAmmi);
        TextView chipBhai = findViewById(R.id.chipBhai);
        TextView chipHome = findViewById(R.id.chipHome);

        tvBackFakeCall.setOnClickListener(v -> finish());

        chipAmmi.setOnClickListener(v -> etCallerName.setText(R.string.preset_ammi));
        chipBhai.setOnClickListener(v -> etCallerName.setText(R.string.preset_bhai));
        chipHome.setOnClickListener(v -> etCallerName.setText(R.string.preset_home));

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
                int secLeft = (int) Math.ceil(millisUntilFinished / 1000.0);
                tvScheduleStatus.setText(
                        getString(R.string.msg_call_scheduled_format, callerName, secLeft));
            }

            @Override
            public void onFinish() {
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
        Intent intent = new Intent(FakeCallActivity.this, IncomingCallActivity.class);
        intent.putExtra(IncomingCallActivity.EXTRA_CALLER_NAME, callerName);
        startActivity(intent);
    }

    private void cancelScheduledCall() {
        cancelExistingTimer();
        resetScheduleUi();
        Toast.makeText(this, R.string.msg_call_cancelled, Toast.LENGTH_SHORT).show();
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
    protected void onDestroy() {
        super.onDestroy();
        cancelExistingTimer();
    }
}