package com.example.concertx.ui.booking

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.animation.OvershootInterpolator
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.example.concertx.R
import com.example.concertx.data.Concert
import com.example.concertx.data.DatabaseHelper
import com.example.concertx.data.SessionManager
import com.example.concertx.data.booking.BookingRequest
import com.example.concertx.data.booking.PaymentMethod
import com.example.concertx.data.booking.Pricing
import com.example.concertx.data.booking.SeatSection
import com.example.concertx.data.booking.TicketCodes
import com.example.concertx.databinding.ActivityCheckoutBinding
import com.example.concertx.databinding.ItemPaymentMethodBinding
import com.example.concertx.ui.ticket.TicketActivity
import com.example.concertx.ui.widget.ForgeOverlay
import com.example.concertx.util.Formatters
import com.example.concertx.util.PosterLoader
import com.example.concertx.util.applySystemBarsPadding
import com.example.concertx.util.showToast

class CheckoutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCheckoutBinding
    private lateinit var databaseHelper: DatabaseHelper
    private lateinit var concert: Concert
    private lateinit var section: SeatSection
    private var seats: List<String> = emptyList()
    private var quantity = 0
    private var method = PaymentMethod.QRIS
    private val methodCards = mutableMapOf<PaymentMethod, ItemPaymentMethodBinding>()
    private var isProcessing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityCheckoutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        databaseHelper = DatabaseHelper.getInstance(this)
        val loaded = databaseHelper.getConcert(intent.getIntExtra(EXTRA_CONCERT_ID, -1))
        section = SeatSection.fromName(intent.getStringExtra(EXTRA_SECTION))
        seats = intent.getStringArrayListExtra(EXTRA_SEATS).orEmpty()
        quantity = intent.getIntExtra(EXTRA_QUANTITY, 0)
        if (loaded == null || quantity <= 0) {
            finish()
            return
        }
        concert = loaded
        method = PaymentMethod.fromName(savedInstanceState?.getString(STATE_METHOD))

        binding.toolbar.setNavigationOnClickListener { finish() }
        bindSummary()
        buildMethodCards()
        selectMethod(method)
        binding.slidePay.onConfirmed = { placeOrder() }
        playEntrance()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_METHOD, method.name)
    }

    private fun bindSummary() {
        PosterLoader.load(binding.imagePoster, concert.image)
        binding.textTitle.text = concert.title
        binding.textWhen.text = getString(R.string.booking_venue_line, concert.venue, Formatters.date(concert.date))
        val sectionName = getString(section.labelRes)
        binding.textTickets.text = if (seats.isEmpty()) {
            resources.getQuantityString(R.plurals.booking_summary_standing, quantity, quantity, sectionName)
        } else {
            resources.getQuantityString(R.plurals.booking_summary_seats, quantity, quantity, sectionName, seats.joinToString(", "))
        }
        binding.textTicketsLabel.text = getString(
            R.string.checkout_tickets_line,
            quantity,
            Formatters.rupiah(this, section.price(concert.price))
        )
        binding.textTicketsPrice.text = Formatters.rupiah(this, Pricing.ticketsSubtotal(section, concert.price, quantity))
        binding.textFeeLabel.text = getString(R.string.checkout_fee_line, quantity)
        binding.textFee.text = Formatters.rupiah(this, Pricing.serviceFee(quantity))
        binding.textTotal.text = Formatters.rupiah(this, total())
    }

    private fun total(): Long = Pricing.total(section, concert.price, quantity)

    private fun buildMethodCards() {
        val inflater = LayoutInflater.from(this)
        PaymentMethod.entries.forEach { item ->
            val card = ItemPaymentMethodBinding.inflate(inflater, binding.layoutMethods, false)
            card.imageIcon.setImageResource(item.iconRes)
            card.textName.setText(item.labelRes)
            card.textDescription.setText(item.descriptionRes)
            card.root.setOnClickListener { selectMethod(item) }
            binding.layoutMethods.addView(card.root)
            methodCards[item] = card
        }
    }

    private fun selectMethod(item: PaymentMethod) {
        method = item
        methodCards.forEach { (key, card) -> card.root.isChecked = key == item }
        methodCards[item]?.root?.let { card ->
            card.scaleX = PRESSED_SCALE
            card.scaleY = PRESSED_SCALE
            card.animate().scaleX(1f).scaleY(1f).setDuration(SELECT_ANIMATION_MILLIS)
                .setInterpolator(OvershootInterpolator()).start()
        }
        binding.slidePay.text = if (item.needsOnlinePayment) {
            getString(R.string.checkout_pay, Formatters.rupiah(this, total()))
        } else {
            getString(R.string.checkout_book_pay_later)
        }
    }

    private fun placeOrder() {
        if (isProcessing) return
        val userId = SessionManager(this).userId
        if (userId == SessionManager.NO_USER) return
        isProcessing = true
        val overlay = binding.forgeOverlay
        ForgeOverlay.show(overlay, R.string.forge_status_reserving)
        overlay.forge.build(RESERVE_BUILD_MILLIS) {
            val now = System.currentTimeMillis()
            val request = BookingRequest(
                userId = userId,
                concertId = concert.id,
                section = section,
                seats = seats,
                quantity = quantity,
                paymentMethod = method,
                totalPrice = total(),
                ticketCode = TicketCodes.newCode(),
                createdAt = now,
                paymentDeadline = now + Pricing.PAYMENT_WINDOW_MILLIS
            )
            val transactionId = databaseHelper.createBooking(request)
            if (transactionId == null) {
                ForgeOverlay.hide(overlay)
                showToast(R.string.checkout_failed)
                finish()
                return@build
            }
            setResult(RESULT_OK)
            if (method.needsOnlinePayment) {
                ForgeOverlay.message(overlay, R.string.forge_status_reserved)
                overlay.forge.stamp(getString(R.string.forge_stamp_reserved)) {
                    overlay.root.postDelayed({
                        startActivity(PaymentActivity.newIntent(this, transactionId))
                        overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, R.anim.slide_up_in, R.anim.fade_out)
                        finish()
                    }, STAMP_HOLD_MILLIS)
                }
            } else {
                overlay.forge.stamp(getString(R.string.forge_stamp_booked)) {
                    ForgeOverlay.message(overlay, R.string.forge_status_printing)
                    overlay.forge.print {
                        startActivity(TicketActivity.newIntent(this, transactionId, celebrate = true))
                        overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, R.anim.fade_in, R.anim.fade_out)
                        finish()
                    }
                }
            }
        }
    }

    private fun playEntrance() {
        val content = binding.content
        for (index in 0 until content.childCount) {
            val child = content.getChildAt(index)
            child.alpha = 0f
            child.translationY = ENTRANCE_SLIDE_DP * resources.displayMetrics.density
            child.animate().alpha(1f).translationY(0f)
                .setStartDelay(index * ENTRANCE_STAGGER_MILLIS)
                .setDuration(ENTRANCE_DURATION_MILLIS)
                .setInterpolator(FastOutSlowInInterpolator())
                .start()
        }
    }

    companion object {
        private const val EXTRA_CONCERT_ID = "extra_concert_id"
        private const val EXTRA_SECTION = "extra_section"
        private const val EXTRA_SEATS = "extra_seats"
        private const val EXTRA_QUANTITY = "extra_quantity"
        private const val STATE_METHOD = "state_method"
        private const val PRESSED_SCALE = 0.96f
        private const val SELECT_ANIMATION_MILLIS = 260L
        private const val RESERVE_BUILD_MILLIS = 1500L
        private const val STAMP_HOLD_MILLIS = 450L
        private const val ENTRANCE_SLIDE_DP = 20f
        private const val ENTRANCE_STAGGER_MILLIS = 35L
        private const val ENTRANCE_DURATION_MILLIS = 350L

        fun newIntent(
            context: Context,
            concertId: Int,
            section: SeatSection,
            seats: List<String>,
            quantity: Int
        ): Intent = Intent(context, CheckoutActivity::class.java)
            .putExtra(EXTRA_CONCERT_ID, concertId)
            .putExtra(EXTRA_SECTION, section.name)
            .putStringArrayListExtra(EXTRA_SEATS, ArrayList(seats))
            .putExtra(EXTRA_QUANTITY, quantity)
    }
}
