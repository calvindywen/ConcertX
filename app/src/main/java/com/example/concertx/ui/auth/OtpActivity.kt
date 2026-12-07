package com.example.concertx.ui.auth

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.CountDownTimer
import android.view.animation.AnimationUtils
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.example.concertx.R
import com.example.concertx.data.DatabaseHelper
import com.example.concertx.data.OtpStore
import com.example.concertx.data.SessionManager
import com.example.concertx.databinding.ActivityOtpBinding
import com.example.concertx.ui.home.HomeActivity
import com.example.concertx.util.OtpGenerator
import com.example.concertx.util.OtpNotifier
import com.example.concertx.util.SmsSender
import com.example.concertx.util.applySystemBarsPadding
import com.example.concertx.util.showToast
import com.example.concertx.util.trimmedText

class OtpActivity : AppCompatActivity() {

    private enum class DeliveryState { PREPARING, SENDING_SMS, SMS_SENT, SMS_FAILED, NO_SIM, NOTIFIED, NEED_PERMISSION }

    private lateinit var binding: ActivityOtpBinding
    private lateinit var otpStore: OtpStore
    private var userId = SessionManager.NO_USER
    private var phoneSuffix = ""
    private var deliveryState = DeliveryState.PREPARING
    private var pendingFallbackState = DeliveryState.NOTIFIED
    private var resendTimer: CountDownTimer? = null
    private var isReceiverRegistered = false

    private val smsSentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (resultCode == Activity.RESULT_OK) {
                renderDelivery(DeliveryState.SMS_SENT)
            } else {
                deliverByNotification(DeliveryState.SMS_FAILED)
            }
        }
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                deliverByNotification(pendingFallbackState)
            } else {
                renderDelivery(DeliveryState.NEED_PERMISSION)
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
        val user = DatabaseHelper.getInstance(this).getUser(userId)
        if (user == null || otpStore.code == null) {
            finish()
            return
        }
        phoneSuffix = user.phoneNumber.takeLast(PHONE_SUFFIX_LENGTH)

        ContextCompat.registerReceiver(
            this,
            smsSentReceiver,
            IntentFilter(SmsSender.ACTION_SMS_SENT),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        isReceiverRegistered = true
        binding.buttonSubmit.setOnClickListener { submitCode() }
        binding.textResend.setOnClickListener { resendCode() }
        binding.buttonNotifyCode.setOnClickListener { deliverByNotification(DeliveryState.NOTIFIED) }
        renderResendState()

        val savedState = savedInstanceState?.getString(STATE_DELIVERY)
        if (savedState == null) {
            sendCurrentCode()
        } else {
            renderDelivery(DeliveryState.valueOf(savedState), animate = false)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_DELIVERY, deliveryState.name)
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
            enteredCode != otpStore.code -> {
                showToast(R.string.error_otp_invalid)
                binding.editCode.startAnimation(AnimationUtils.loadAnimation(this, R.anim.shake))
            }
            System.currentTimeMillis() - otpStore.sentAt >= OTP_VALIDITY_MILLIS ->
                showToast(R.string.error_otp_expired)
            else -> {
                SessionManager(this).saveUser(userId)
                otpStore.clear()
                OtpNotifier.clear(this)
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
        otpStore.recordResend(OtpGenerator.generate(), System.currentTimeMillis())
        if (otpStore.resendCount >= MAX_RESENDS) showToast(R.string.otp_resent_last)
        renderResendState()
        sendCurrentCode()
    }

    private fun sendCurrentCode() {
        val code = otpStore.code ?: return
        val user = DatabaseHelper.getInstance(this).getUser(userId) ?: return
        if (!OtpNotifier.canSendSms(this) || !SmsSender.hasPermission(this)) {
            deliverByNotification(DeliveryState.NO_SIM)
            return
        }
        renderDelivery(DeliveryState.SENDING_SMS)
        if (!SmsSender.send(this, user.phoneNumber, getString(R.string.otp_sms_message, code))) {
            deliverByNotification(DeliveryState.SMS_FAILED)
        }
    }

    private fun deliverByNotification(reason: DeliveryState) {
        val code = otpStore.code ?: return
        if (!OtpNotifier.hasPermission(this)) {
            pendingFallbackState = reason
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        if (OtpNotifier.post(this, code)) {
            renderDelivery(reason)
        } else {
            renderDelivery(DeliveryState.NEED_PERMISSION)
        }
    }

    private fun renderDelivery(state: DeliveryState, animate: Boolean = true) {
        deliveryState = state
        val (icon, tint) = when (state) {
            DeliveryState.PREPARING, DeliveryState.SENDING_SMS -> R.drawable.ic_sms to R.color.brand_primary
            DeliveryState.SMS_SENT -> R.drawable.ic_check_circle to R.color.status_success
            DeliveryState.SMS_FAILED, DeliveryState.NO_SIM, DeliveryState.NOTIFIED ->
                R.drawable.ic_notifications to R.color.status_warning
            DeliveryState.NEED_PERMISSION -> R.drawable.ic_error to R.color.status_error
        }
        val message = when (state) {
            DeliveryState.PREPARING -> getString(R.string.otp_status_preparing)
            DeliveryState.SENDING_SMS -> getString(R.string.otp_status_sending_sms, phoneSuffix)
            DeliveryState.SMS_SENT -> getString(R.string.otp_status_sms_sent, phoneSuffix)
            DeliveryState.SMS_FAILED -> getString(R.string.otp_status_sms_failed)
            DeliveryState.NO_SIM -> getString(R.string.otp_status_no_sim)
            DeliveryState.NOTIFIED -> getString(R.string.otp_status_notified)
            DeliveryState.NEED_PERMISSION -> getString(R.string.otp_status_need_notification_permission)
        }
        val update = {
            binding.progressDelivery.isVisible =
                state == DeliveryState.PREPARING || state == DeliveryState.SENDING_SMS
            binding.imageDelivery.setImageResource(icon)
            binding.imageDelivery.setColorFilter(ContextCompat.getColor(this, tint))
            binding.textDelivery.text = message
            binding.buttonNotifyCode.isVisible = state == DeliveryState.SMS_SENT ||
                state == DeliveryState.SENDING_SMS || state == DeliveryState.NEED_PERMISSION
        }
        if (!animate) {
            update()
            return
        }
        binding.cardDelivery.animate().cancel()
        binding.cardDelivery.animate()
            .alpha(0f)
            .scaleX(STATUS_SHRINK)
            .scaleY(STATUS_SHRINK)
            .setDuration(STATUS_ANIMATION_MILLIS)
            .withEndAction {
                update()
                binding.cardDelivery.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(STATUS_ANIMATION_MILLIS)
                    .start()
            }
            .start()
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
        private const val STATE_DELIVERY = "state_delivery"
        private const val OTP_VALIDITY_MILLIS = 3 * 60 * 1000L
        private const val RESEND_COOLDOWN_MILLIS = 30 * 1000L
        private const val COUNTDOWN_INTERVAL_MILLIS = 1000L
        private const val MAX_RESENDS = 3
        private const val PHONE_SUFFIX_LENGTH = 4
        private const val STATUS_ANIMATION_MILLIS = 150L
        private const val STATUS_SHRINK = 0.96f

        fun newIntent(context: Context, userId: Long): Intent =
            Intent(context, OtpActivity::class.java).putExtra(EXTRA_USER_ID, userId)
    }
}
