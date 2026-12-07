package com.example.concertx.ui.booking

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.example.concertx.R
import com.example.concertx.data.DatabaseHelper
import com.example.concertx.data.SessionManager
import com.example.concertx.data.TransactionItem
import com.example.concertx.data.booking.PaymentMethod
import com.example.concertx.data.booking.Pricing
import com.example.concertx.data.booking.TicketStatus
import com.example.concertx.databinding.ActivityPaymentBinding
import com.example.concertx.ui.ticket.TicketActivity
import com.example.concertx.ui.widget.ForgeOverlay
import com.example.concertx.util.Formatters
import com.example.concertx.util.QrCodes
import com.example.concertx.util.applySystemBarsPadding
import com.example.concertx.util.showToast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Locale

class PaymentActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPaymentBinding
    private lateinit var databaseHelper: DatabaseHelper
    private lateinit var item: TransactionItem
    private var countdown: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityPaymentBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        databaseHelper = DatabaseHelper.getInstance(this)
        val loaded = databaseHelper.getTransaction(intent.getLongExtra(EXTRA_TRANSACTION_ID, -1L))
        if (loaded == null) {
            finish()
            return
        }
        item = loaded
        if (item.status != TicketStatus.WAITING_PAYMENT && item.status != TicketStatus.EXPIRED) {
            openTicket(celebrate = false)
            return
        }

        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.textAmount.text = Formatters.rupiah(this, item.totalPrice)
        binding.textDeadline.text = getString(R.string.payment_deadline, Formatters.dateTime(item.paymentDeadline))
        binding.textMethod.setText(item.paymentMethod.labelRes)
        bindMethod()
        binding.slidePay.text = getString(R.string.payment_simulate)
        binding.slidePay.onConfirmed = { simulatePayment() }
        binding.buttonCancel.setOnClickListener { confirmCancel() }
        binding.buttonCopy.setOnClickListener { copyVirtualAccount() }

        binding.cardMethod.alpha = 0f
        binding.cardMethod.translationY = CARD_SLIDE_DP * resources.displayMetrics.density
        binding.cardMethod.animate().alpha(1f).translationY(0f).setStartDelay(CARD_DELAY_MILLIS)
            .setDuration(CARD_DURATION_MILLIS).setInterpolator(FastOutSlowInInterpolator()).start()
    }

    override fun onStart() {
        super.onStart()
        if (::item.isInitialized) startCountdown()
    }

    override fun onStop() {
        countdown?.cancel()
        countdown = null
        super.onStop()
    }

    private fun bindMethod() {
        when (item.paymentMethod) {
            PaymentMethod.QRIS -> {
                binding.imageQr.isVisible = true
                val size = resources.getDimensionPixelSize(R.dimen.payment_qr_size)
                binding.imageQr.setImageBitmap(
                    QrCodes.create(getString(R.string.payment_qris_payload, item.ticketCode, item.totalPrice), size)
                )
                binding.textInstructions.setText(R.string.payment_qris_steps)
            }
            PaymentMethod.VIRTUAL_ACCOUNT -> {
                binding.layoutVa.isVisible = true
                binding.textVa.text = virtualAccountNumber()
                binding.textInstructions.setText(R.string.payment_va_steps)
            }
            PaymentMethod.E_WALLET -> {
                val phone = DatabaseHelper.getInstance(this).getUser(SessionManager(this).userId)?.phoneNumber.orEmpty()
                binding.textInstructions.text = getString(R.string.payment_ewallet_steps, phone)
            }
            PaymentMethod.PAY_AT_VENUE -> binding.textInstructions.setText(R.string.payment_venue_description)
        }
    }

    private fun virtualAccountNumber(): String {
        val digits = String.format(Locale.US, VA_FORMAT, (item.transactionId * VA_MULTIPLIER + item.createdAt % VA_MODULO) % VA_MODULO)
        return VA_PREFIX + digits.chunked(VA_GROUP).joinToString(" ")
    }

    private fun copyVirtualAccount() {
        val clipboard = getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(
            ClipData.newPlainText(getString(R.string.payment_va), virtualAccountNumber().replace(" ", ""))
        )
        showToast(R.string.payment_va_copied)
    }

    private fun startCountdown() {
        countdown?.cancel()
        val remaining = item.paymentDeadline - System.currentTimeMillis()
        if (remaining <= 0 || item.status == TicketStatus.EXPIRED) {
            showExpired()
            return
        }
        countdown = object : CountDownTimer(remaining, COUNTDOWN_TICK_MILLIS) {
            override fun onTick(millisUntilFinished: Long) {
                binding.textCountdown.text = Formatters.countdown(millisUntilFinished)
                val fraction = millisUntilFinished.toFloat() / Pricing.PAYMENT_WINDOW_MILLIS
                binding.progressCountdown.setProgressCompat((fraction * PROGRESS_MAX).toInt(), true)
            }

            override fun onFinish() {
                databaseHelper.expireOverduePayments(System.currentTimeMillis())
                showExpired()
            }
        }.start()
    }

    private fun showExpired() {
        binding.textCountdown.text = Formatters.countdown(0)
        binding.progressCountdown.setProgressCompat(0, true)
        binding.cardMethod.isVisible = false
        binding.layoutExpired.isVisible = true
        binding.layoutExpired.alpha = 0f
        binding.layoutExpired.animate().alpha(1f).setDuration(CARD_DURATION_MILLIS).start()
        binding.slidePay.isEnabled = false
        binding.buttonCancel.isVisible = false
    }

    private fun simulatePayment() {
        countdown?.cancel()
        val overlay = binding.forgeOverlay
        ForgeOverlay.show(overlay, R.string.payment_processing)
        overlay.forge.build(PROCESSING_MILLIS) {
            if (!databaseHelper.markPaid(item.transactionId, System.currentTimeMillis())) {
                ForgeOverlay.hide(overlay)
                showToast(R.string.payment_failed)
                databaseHelper.expireOverduePayments(System.currentTimeMillis())
                showExpired()
                return@build
            }
            ForgeOverlay.message(overlay, R.string.payment_success)
            overlay.forge.stamp(getString(R.string.forge_stamp_paid)) {
                ForgeOverlay.message(overlay, R.string.forge_status_printing)
                overlay.forge.print { openTicket(celebrate = true) }
            }
        }
    }

    private fun confirmCancel() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.cancel_dialog_title)
            .setMessage(R.string.cancel_dialog_message)
            .setNegativeButton(R.string.action_keep_booking, null)
            .setPositiveButton(R.string.action_cancel_booking) { _, _ ->
                if (databaseHelper.cancelBooking(item.transactionId)) {
                    showToast(R.string.booking_cancelled)
                }
                finish()
            }
            .show()
    }

    private fun openTicket(celebrate: Boolean) {
        startActivity(TicketActivity.newIntent(this, item.transactionId, celebrate))
        overrideActivityTransition(
            OVERRIDE_TRANSITION_OPEN,
            if (celebrate) R.anim.fade_in else R.anim.slide_up_in,
            R.anim.fade_out
        )
        finish()
    }

    companion object {
        private const val EXTRA_TRANSACTION_ID = "extra_transaction_id"
        private const val COUNTDOWN_TICK_MILLIS = 1000L
        private const val PROGRESS_MAX = 1000
        private const val PROCESSING_MILLIS = 2200L
        private const val CARD_SLIDE_DP = 32f
        private const val CARD_DELAY_MILLIS = 150L
        private const val CARD_DURATION_MILLIS = 420L
        private const val VA_PREFIX = "8808 "
        private const val VA_FORMAT = "%012d"
        private const val VA_GROUP = 4
        private const val VA_MULTIPLIER = 7919L
        private const val VA_MODULO = 1_000_000_000_000L

        fun newIntent(context: Context, transactionId: Long): Intent =
            Intent(context, PaymentActivity::class.java).putExtra(EXTRA_TRANSACTION_ID, transactionId)
    }
}
