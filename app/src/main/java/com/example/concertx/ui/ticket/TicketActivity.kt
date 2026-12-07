package com.example.concertx.ui.ticket

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.LinearLayout
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.example.concertx.R
import com.example.concertx.data.DatabaseHelper
import com.example.concertx.data.SessionManager
import com.example.concertx.data.TransactionItem
import com.example.concertx.data.booking.TicketCodes
import com.example.concertx.data.booking.TicketStatus
import com.example.concertx.databinding.ActivityTicketBinding
import com.example.concertx.databinding.ViewTicketFieldBinding
import com.example.concertx.ui.booking.PaymentActivity
import com.example.concertx.ui.booking.SeatViewActivity
import com.example.concertx.util.FeedInterpolator
import com.example.concertx.util.Formatters
import com.example.concertx.util.PosterLoader
import com.example.concertx.util.QrCodes
import com.example.concertx.util.StatusStyle
import com.example.concertx.util.applySystemBarsPadding
import com.example.concertx.util.showToast
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class TicketActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTicketBinding
    private lateinit var databaseHelper: DatabaseHelper
    private var transactionId = -1L
    private var hasAnimatedEntrance = false
    private var shouldPrint = false
    private var printAnimator: ValueAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityTicketBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        databaseHelper = DatabaseHelper.getInstance(this)
        transactionId = intent.getLongExtra(EXTRA_TRANSACTION_ID, -1L)
        binding.toolbar.setNavigationOnClickListener { finish() }
        hasAnimatedEntrance = savedInstanceState != null
        shouldPrint = savedInstanceState == null && intent.getBooleanExtra(EXTRA_CELEBRATE, false)
    }

    override fun onDestroy() {
        printAnimator?.cancel()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        val item = databaseHelper.getTransaction(transactionId)
        if (item == null) {
            finish()
            return
        }
        bind(item)
        if (!hasAnimatedEntrance) {
            hasAnimatedEntrance = true
            if (shouldPrint) playPrint() else playEntrance()
        }
    }

    override fun onPause() {
        setMaxBrightness(false)
        super.onPause()
    }

    private fun bind(item: TransactionItem) {
        PosterLoader.load(binding.imagePoster, item.image)
        binding.textTitle.text = item.title
        binding.textArtist.text = item.artist
        StatusStyle.apply(binding.chipStatus, item.status)
        bindFields(item)

        binding.textCode.text = item.ticketCode
        val qr = QrCodes.create(TicketCodes.qrPayload(item.ticketCode), resources.getDimensionPixelSize(R.dimen.ticket_qr_size))
        binding.imageQr.setImageBitmap(qr)
        val showQr = item.status.canEnter
        binding.imageQr.colorFilter = if (showQr) null else greyscale()
        binding.imageQr.alpha = if (showQr) 1f else INACTIVE_QR_ALPHA
        binding.textQrHint.text = when (item.status) {
            TicketStatus.PAID -> getString(R.string.ticket_hint_paid)
            TicketStatus.PAY_AT_VENUE -> getString(R.string.ticket_hint_pay_at_venue, Formatters.rupiah(this, item.totalPrice))
            TicketStatus.WAITING_PAYMENT -> getString(R.string.ticket_hint_waiting, Formatters.dateTime(item.paymentDeadline))
            TicketStatus.CHECKED_IN -> getString(R.string.ticket_hint_checked_in, Formatters.dateTime(item.checkedInAt))
            TicketStatus.CANCELLED -> getString(R.string.ticket_hint_cancelled)
            TicketStatus.EXPIRED -> getString(R.string.ticket_hint_expired)
        }
        if (item.status == TicketStatus.WAITING_PAYMENT) {
            binding.imageQr.setImageBitmap(null)
            binding.imageQr.setImageResource(R.drawable.ic_lock_clock)
            binding.imageQr.alpha = 1f
            binding.imageQr.colorFilter = null
        }
        val wasStampVisible = binding.textStamp.isVisible
        binding.textStamp.isVisible = item.status == TicketStatus.CHECKED_IN
        if (binding.textStamp.isVisible && !wasStampVisible) stampIn()

        binding.buttonPayNow.isVisible = item.status == TicketStatus.WAITING_PAYMENT
        binding.buttonPayNow.setOnClickListener { startActivity(PaymentActivity.newIntent(this, item.transactionId)) }
        binding.buttonCancel.isVisible = item.status == TicketStatus.WAITING_PAYMENT || item.status == TicketStatus.PAY_AT_VENUE
        binding.buttonCancel.setOnClickListener { confirmCancel(item) }
        binding.buttonRemove.isVisible = !item.status.isActive
        binding.buttonRemove.setOnClickListener { confirmRemove(item) }
        binding.buttonViewSeat.setOnClickListener {
            startActivity(SeatViewActivity.newIntent(this, item.section, item.seats.firstOrNull()))
        }
        setMaxBrightness(showQr)
    }

    private fun bindFields(item: TransactionItem) {
        binding.layoutFields.removeAllViews()
        val holder = databaseHelper.getUser(item.userId)?.username.orEmpty()
        val seatsValue = if (item.seats.isEmpty()) {
            getString(R.string.ticket_standing_value, item.quantity)
        } else {
            item.seats.joinToString(SEAT_SEPARATOR)
        }
        val fields = listOf(
            R.string.ticket_field_date to Formatters.date(item.date),
            R.string.ticket_field_venue to getString(R.string.ticket_venue_value, item.venue, item.city),
            R.string.ticket_field_section to getString(item.section.labelRes),
            R.string.ticket_field_seats to seatsValue,
            R.string.ticket_field_holder to holder,
            R.string.ticket_field_payment to getString(item.paymentMethod.labelRes),
            R.string.ticket_field_total to Formatters.rupiah(this, item.totalPrice),
            R.string.ticket_field_booked to Formatters.dateTime(item.createdAt)
        )
        val inflater = LayoutInflater.from(this)
        fields.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEach { (labelRes, value) ->
                val field = ViewTicketFieldBinding.inflate(inflater, row, false)
                field.textLabel.setText(labelRes)
                field.textValue.text = value
                row.addView(field.root)
            }
            binding.layoutFields.addView(row)
        }
    }

    private fun playEntrance() {
        val card = binding.cardTicket
        card.cameraDistance = CAMERA_DISTANCE * resources.displayMetrics.density
        card.pivotY = 0f
        card.rotationX = ENTRANCE_ROTATION
        card.alpha = 0f
        card.animate()
            .rotationX(0f)
            .alpha(1f)
            .setDuration(ENTRANCE_DURATION_MILLIS)
            .setInterpolator(FastOutSlowInInterpolator())
            .start()
        listOf(binding.buttonPayNow, binding.buttonViewSeat, binding.buttonCancel, binding.buttonRemove)
            .forEachIndexed { index, button ->
                button.alpha = 0f
                button.animate().alpha(1f).setStartDelay(BUTTON_DELAY_MILLIS + index * BUTTON_STAGGER_MILLIS)
                    .setDuration(BUTTON_DURATION_MILLIS).start()
            }
    }

    private fun playPrint() {
        val card = binding.cardTicket
        val buttons = listOf(binding.buttonPayNow, binding.buttonViewSeat, binding.buttonCancel, binding.buttonRemove)
        buttons.forEach { it.alpha = 0f }
        binding.printer.isVisible = true
        binding.printer.translationY = PRINTER_RISE_DP * resources.displayMetrics.density
        binding.printer.animate().translationY(0f).setDuration(PRINTER_RISE_MILLIS)
            .setInterpolator(FastOutSlowInInterpolator()).start()
        card.visibility = View.INVISIBLE
        card.doOnPreDraw {
            val distance = (binding.scroll.height - card.top).toFloat().coerceAtLeast(card.height.toFloat())
            card.translationY = distance
            card.visibility = View.VISIBLE
            binding.printer.setPrinting(true)
            val feed = FeedInterpolator(PRINT_STEPS)
            var lastStep = -1
            printAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                startDelay = PRINTER_RISE_MILLIS
                duration = PRINT_MILLIS
                addUpdateListener {
                    val t = it.animatedValue as Float
                    card.translationY = distance * (1f - feed.getInterpolation(t))
                    val step = feed.stepOf(t)
                    if (step != lastStep) {
                        lastStep = step
                        card.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        card.translationY = 0f
                        finishPrint(buttons)
                    }
                })
                start()
            }
        }
    }

    private fun finishPrint(buttons: List<View>) {
        binding.printer.setPrinting(false)
        binding.printer.animate()
            .translationY(binding.printer.height.toFloat())
            .setStartDelay(PRINTER_HIDE_DELAY_MILLIS)
            .setDuration(PRINTER_RISE_MILLIS)
            .withEndAction { binding.printer.isVisible = false }
            .start()
        binding.cardTicket.animate().scaleX(TEAR_SCALE).scaleY(TEAR_SCALE).setDuration(TEAR_MILLIS)
            .withEndAction {
                binding.cardTicket.animate().scaleX(1f).scaleY(1f).setDuration(TEAR_MILLIS)
                    .setInterpolator(OvershootInterpolator()).start()
            }.start()
        binding.confetti.burst()
        binding.root.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        buttons.forEachIndexed { index, button ->
            button.animate().alpha(1f).setStartDelay(BUTTON_DELAY_MILLIS / 2 + index * BUTTON_STAGGER_MILLIS)
                .setDuration(BUTTON_DURATION_MILLIS).start()
        }
    }

    private fun stampIn() {
        binding.textStamp.scaleX = STAMP_START_SCALE
        binding.textStamp.scaleY = STAMP_START_SCALE
        binding.textStamp.alpha = 0f
        binding.textStamp.animate().scaleX(1f).scaleY(1f).alpha(1f)
            .setStartDelay(STAMP_DELAY_MILLIS)
            .setDuration(STAMP_DURATION_MILLIS)
            .setInterpolator(OvershootInterpolator())
            .start()
    }

    private fun greyscale(): ColorMatrixColorFilter =
        ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })

    private fun setMaxBrightness(enabled: Boolean) {
        val params = window.attributes
        params.screenBrightness = if (enabled) {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        } else {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = params
    }

    private fun confirmCancel(item: TransactionItem) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.cancel_dialog_title)
            .setMessage(R.string.cancel_dialog_message)
            .setNegativeButton(R.string.action_keep_booking, null)
            .setPositiveButton(R.string.action_cancel_booking) { _, _ ->
                if (databaseHelper.cancelBooking(item.transactionId)) showToast(R.string.booking_cancelled)
                databaseHelper.getTransaction(item.transactionId)?.let(::bind)
            }
            .show()
    }

    private fun confirmRemove(item: TransactionItem) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_dialog_title)
            .setMessage(getString(R.string.delete_dialog_message, item.title))
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ ->
                if (databaseHelper.deleteTransaction(item.transactionId)) showToast(R.string.transaction_deleted)
                finish()
            }
            .show()
    }

    companion object {
        private const val EXTRA_TRANSACTION_ID = "extra_transaction_id"
        private const val EXTRA_CELEBRATE = "extra_celebrate"
        private const val SEAT_SEPARATOR = ", "
        private const val INACTIVE_QR_ALPHA = 0.25f
        private const val CAMERA_DISTANCE = 8000f
        private const val ENTRANCE_ROTATION = -70f
        private const val ENTRANCE_DURATION_MILLIS = 700L
        private const val BUTTON_DELAY_MILLIS = 450L
        private const val BUTTON_STAGGER_MILLIS = 70L
        private const val BUTTON_DURATION_MILLIS = 300L
        private const val STAMP_START_SCALE = 2.4f
        private const val STAMP_DELAY_MILLIS = 500L
        private const val STAMP_DURATION_MILLIS = 380L
        private const val PRINT_STEPS = 9
        private const val PRINT_MILLIS = 2100L
        private const val PRINTER_RISE_DP = 60f
        private const val PRINTER_RISE_MILLIS = 320L
        private const val PRINTER_HIDE_DELAY_MILLIS = 250L
        private const val TEAR_SCALE = 0.97f
        private const val TEAR_MILLIS = 120L

        fun newIntent(context: Context, transactionId: Long, celebrate: Boolean = false): Intent =
            Intent(context, TicketActivity::class.java)
                .putExtra(EXTRA_TRANSACTION_ID, transactionId)
                .putExtra(EXTRA_CELEBRATE, celebrate)
    }
}
