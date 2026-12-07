package com.example.concertx.ui.auth

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.CountDownTimer
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.concertx.R
import com.example.concertx.data.DatabaseHelper
import com.example.concertx.data.OtpStore
import com.example.concertx.data.SessionManager
import com.example.concertx.databinding.ActivityOtpBinding
import com.example.concertx.ui.home.HomeActivity
import com.example.concertx.util.OtpGenerator
import com.example.concertx.util.SmsSender
import com.example.concertx.util.applySystemBarsPadding
import com.example.concertx.util.showToast
import com.example.concertx.util.trimmedText
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class OtpActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOtpBinding
    private lateinit var otpStore: OtpStore
    private var userId = SessionManager.NO_USER
    private var resendTimer: CountDownTimer? = null
    private var isReceiverRegistered = false
    private val smsSentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (resultCode == Activity.RESULT_OK) {
                showToast(R.string.otp_sent)
            } else {
                showCodeDialog(R.string.otp_sms_failed_title)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityOtpBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        otpStore = OtpStore(this)
        userId = intent.getLongExtra(EXTRA_USER_ID, SessionManager.NO_USER)
        if (userId == SessionManager.NO_USER || otpStore.code == null) {
            finish()
            return
        }

        ContextCompat.registerReceiver(
            this,
            smsSentReceiver,
            IntentFilter(SmsSender.ACTION_SMS_SENT),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        isReceiverRegistered = true
        binding.buttonSubmit.setOnClickListener { submitCode() }
        binding.textResend.setOnClickListener { resendCode() }
        binding.buttonShowCode.setOnClickListener { showCodeDialog(R.string.otp_show_code_title) }
        renderResendState()
        if (savedInstanceState == null) sendCurrentCode()
    }

    override fun onDestroy() {
        if (isReceiverRegistered) {
            unregisterReceiver(smsSentReceiver)
            isReceiverRegistered = false
        }
        resendTimer?.cancel()
        resendTimer = null
        super.onDestroy()
    }

    private fun submitCode() {
        val enteredCode = binding.editCode.trimmedText()
        when {
            enteredCode.isEmpty() -> showToast(R.string.error_otp_required)
            enteredCode != otpStore.code -> showToast(R.string.error_otp_invalid)
            System.currentTimeMillis() - otpStore.sentAt >= OTP_VALIDITY_MILLIS ->
                showToast(R.string.error_otp_expired)
            else -> {
                SessionManager(this).saveUser(userId)
                otpStore.clear()
                startActivity(
                    Intent(this, HomeActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                )
            }
        }
    }

    private fun resendCode() {
        if (otpStore.resendCount >= MAX_RESENDS) {
            showToast(R.string.error_otp_resend_limit)
            renderResendState()
            return
        }
        if (!SmsSender.hasPermission(this)) {
            showToast(R.string.error_sms_permission_denied)
            return
        }
        otpStore.recordResend(OtpGenerator.generate(), System.currentTimeMillis())
        if (otpStore.resendCount >= MAX_RESENDS) showToast(R.string.otp_resent_last)
        renderResendState()
        sendCurrentCode()
    }

    private fun sendCurrentCode() {
        val code = otpStore.code ?: return
        val user = DatabaseHelper.getInstance(this).getUser(userId)
        val queued = user != null && SmsSender.hasPermission(this) &&
            SmsSender.send(this, user.phoneNumber, getString(R.string.otp_sms_message, code))
        if (!queued) showCodeDialog(R.string.otp_sms_failed_title)
    }

    private fun showCodeDialog(@StringRes titleRes: Int) {
        val code = otpStore.code ?: return
        if (isFinishing || isDestroyed) return
        MaterialAlertDialogBuilder(this)
            .setTitle(titleRes)
            .setMessage(getString(R.string.otp_show_code_message, code))
            .setPositiveButton(R.string.otp_use_code) { _, _ ->
                binding.editCode.setText(code)
                binding.editCode.setSelection(code.length)
            }
            .setNegativeButton(R.string.action_close, null)
            .show()
    }

    private fun renderResendState() {
        resendTimer?.cancel()
        resendTimer = null
        if (otpStore.resendCount >= MAX_RESENDS) {
            binding.textResend.isEnabled = false
            binding.textResend.setText(R.string.otp_resend_limit)
            return
        }
        val lastResendAt = otpStore.lastResendAt
        val remaining = RESEND_COOLDOWN_MILLIS - (System.currentTimeMillis() - lastResendAt)
        if (lastResendAt == 0L || remaining <= 0L) {
            binding.textResend.isEnabled = true
            binding.textResend.setText(R.string.otp_resend)
            return
        }
        binding.textResend.isEnabled = false
        updateCountdownText(remaining)
        resendTimer = object : CountDownTimer(remaining, COUNTDOWN_INTERVAL_MILLIS) {
            override fun onTick(millisUntilFinished: Long) {
                updateCountdownText(millisUntilFinished)
            }

            override fun onFinish() {
                binding.textResend.isEnabled = true
                binding.textResend.setText(R.string.otp_resend)
            }
        }.start()
    }

    private fun updateCountdownText(millisRemaining: Long) {
        val seconds = (millisRemaining + COUNTDOWN_INTERVAL_MILLIS - 1) / COUNTDOWN_INTERVAL_MILLIS
        binding.textResend.text = getString(R.string.otp_resend_countdown, seconds.toInt())
    }

    companion object {
        private const val EXTRA_USER_ID = "extra_user_id"
        private const val OTP_VALIDITY_MILLIS = 3 * 60 * 1000L
        private const val RESEND_COOLDOWN_MILLIS = 30 * 1000L
        private const val COUNTDOWN_INTERVAL_MILLIS = 1000L
        private const val MAX_RESENDS = 3

        fun newIntent(context: Context, userId: Long): Intent =
            Intent(context, OtpActivity::class.java).putExtra(EXTRA_USER_ID, userId)
    }
}
