package com.example.concertx.ui.booking

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Rect
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.example.concertx.R
import com.example.concertx.data.Concert
import com.example.concertx.data.DatabaseHelper
import com.example.concertx.data.booking.Pricing
import com.example.concertx.data.booking.Seat
import com.example.concertx.data.booking.SeatSection
import com.example.concertx.data.booking.VenueLayout
import com.example.concertx.databinding.ActivityBookingBinding
import com.example.concertx.databinding.ItemSectionBinding
import com.example.concertx.util.Formatters
import com.example.concertx.util.applySystemBarsPadding
import com.example.concertx.util.showToast
import java.text.NumberFormat
import kotlin.math.min

class BookingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBookingBinding
    private lateinit var databaseHelper: DatabaseHelper
    private lateinit var concert: Concert
    private val sectionCards = mutableMapOf<SeatSection, ItemSectionBinding>()
    private var section: SeatSection? = null
    private var selectedSeats: List<Seat> = emptyList()
    private var standingQuantity = 1
    private var displayedTotal = 0L
    private var totalAnimator: ValueAnimator? = null
    private val checkoutLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) finish()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityBookingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        databaseHelper = DatabaseHelper.getInstance(this)
        val loaded = databaseHelper.getConcert(intent.getIntExtra(EXTRA_CONCERT_ID, -1))
        if (loaded == null) {
            showToast(R.string.error_concert_not_found)
            finish()
            return
        }
        concert = loaded

        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.textConcert.text = concert.title
        binding.textVenue.text = getString(R.string.booking_venue_line, concert.venue, Formatters.date(concert.date))
        binding.venueMap.onSectionSelected = { selectSection(it, fromMap = true) }
        binding.seatPicker.maxSelection = min(Pricing.MAX_TICKETS_PER_BOOKING, concert.stock)
        binding.seatPicker.onSelectionChanged = { seats ->
            selectedSeats = seats
            renderSummary()
        }
        binding.seatPicker.onLimitReached = {
            showToast(getString(R.string.booking_limit_reached, binding.seatPicker.maxSelection))
        }
        binding.buttonMinus.setOnClickListener { changeQuantity(-1) }
        binding.buttonPlus.setOnClickListener { changeQuantity(1) }
        binding.buttonPreview.setOnClickListener { openPreview() }
        binding.buttonContinue.setOnClickListener { continueToCheckout() }
        buildSectionCards()

        standingQuantity = savedInstanceState?.getInt(STATE_QUANTITY, 1) ?: 1
        val savedSection = savedInstanceState?.getString(STATE_SECTION)
        val savedSeats = savedInstanceState?.getStringArrayList(STATE_SEATS).orEmpty()
        if (savedSection != null) {
            selectSection(SeatSection.fromName(savedSection), fromMap = false, preselected = savedSeats)
        } else {
            renderSummary()
        }
        binding.cardSummary.translationY = SUMMARY_SLIDE_DP * resources.displayMetrics.density
        binding.cardSummary.animate().translationY(0f).setDuration(SUMMARY_DURATION_MILLIS)
            .setInterpolator(FastOutSlowInInterpolator()).setStartDelay(SUMMARY_DELAY_MILLIS).start()
    }

    override fun onResume() {
        super.onResume()
        val current = databaseHelper.getConcert(concert.id) ?: return
        concert = current
        binding.seatPicker.maxSelection = min(Pricing.MAX_TICKETS_PER_BOOKING, concert.stock)
        section?.let { if (it.isSeated) refreshSeatMap(it, binding.seatPicker.selectedSeats().map { seat -> seat.label }) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        section?.let { outState.putString(STATE_SECTION, it.name) }
        outState.putStringArrayList(STATE_SEATS, ArrayList(selectedSeats.map { it.label }))
        outState.putInt(STATE_QUANTITY, standingQuantity)
    }

    override fun onDestroy() {
        totalAnimator?.cancel()
        super.onDestroy()
    }

    private fun buildSectionCards() {
        val inflater = LayoutInflater.from(this)
        SeatSection.entries.forEachIndexed { index, item ->
            val card = ItemSectionBinding.inflate(inflater, binding.layoutSections, false)
            card.viewColor.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, item.colorRes))
            card.textName.setText(item.labelRes)
            card.textDescription.text = if (item.isSeated) {
                getString(item.descriptionRes, item.rows * item.seatsPerRow)
            } else {
                getString(item.descriptionRes)
            }
            card.textPrice.text = Formatters.rupiah(this, item.price(concert.price))
            card.root.setOnClickListener { selectSection(item, fromMap = false) }
            card.root.alpha = 0f
            card.root.translationY = CARD_SLIDE_DP * resources.displayMetrics.density
            card.root.animate().alpha(1f).translationY(0f)
                .setStartDelay(CARD_BASE_DELAY_MILLIS + index * CARD_STAGGER_MILLIS)
                .setDuration(CARD_DURATION_MILLIS)
                .setInterpolator(FastOutSlowInInterpolator())
                .start()
            binding.layoutSections.addView(card.root)
            sectionCards[item] = card
        }
    }

    private fun selectSection(item: SeatSection, fromMap: Boolean, preselected: List<String> = emptyList()) {
        if (concert.stock <= 0) {
            showToast(R.string.booking_sold_out)
            return
        }
        val changed = section != item
        section = item
        binding.venueMap.selectedSection = item
        sectionCards.forEach { (key, card) -> card.root.isChecked = key == item }
        binding.layoutSeats.isVisible = item.isSeated
        binding.layoutStanding.isVisible = !item.isSeated
        binding.buttonPreview.isVisible = true
        if (item.isSeated) {
            binding.textSeatsTitle.text = getString(R.string.booking_seats_title, getString(item.labelRes))
            val color = ColorStateList.valueOf(ContextCompat.getColor(this, item.colorRes))
            binding.legendAvailable.backgroundTintList = color
            binding.legendSelected.backgroundTintList = color
            if (changed || preselected.isNotEmpty()) refreshSeatMap(item, preselected)
        } else {
            selectedSeats = emptyList()
            standingQuantity = standingQuantity.coerceIn(1, maxStanding())
        }
        renderSummary()
        if (fromMap || changed) {
            val target = if (item.isSeated) binding.layoutSeats else binding.layoutStanding
            target.doOnPreDraw {
                binding.scroll.postDelayed({
                    val rect = Rect()
                    target.getDrawingRect(rect)
                    binding.scroll.offsetDescendantRectToMyCoords(target, rect)
                    binding.scroll.smoothScrollTo(0, rect.top - SCROLL_OFFSET_DP.toPx(), SCROLL_DURATION_MILLIS)
                }, SCROLL_DELAY_MILLIS)
            }
        }
    }

    private fun refreshSeatMap(item: SeatSection, preselected: List<String>) {
        val taken = VenueLayout.seededTakenSeats(concert.id, item) + databaseHelper.getBookedSeats(concert.id, item)
        binding.seatPicker.bind(item, taken, preselected)
    }

    private fun maxStanding(): Int = min(Pricing.MAX_TICKETS_PER_BOOKING, concert.stock).coerceAtLeast(1)

    private fun changeQuantity(delta: Int) {
        val next = standingQuantity + delta
        if (next < 1) return
        if (next > maxStanding()) {
            showToast(getString(R.string.booking_limit_reached, maxStanding()))
            return
        }
        standingQuantity = next
        binding.textQuantity.animate().scaleX(QUANTITY_POP).scaleY(QUANTITY_POP).setDuration(QUANTITY_POP_MILLIS)
            .withEndAction { binding.textQuantity.animate().scaleX(1f).scaleY(1f).setDuration(QUANTITY_POP_MILLIS).start() }
            .start()
        renderSummary()
    }

    private fun currentQuantity(): Int = when {
        section == null -> 0
        section?.isSeated == true -> selectedSeats.size
        else -> standingQuantity
    }

    private fun renderSummary() {
        val item = section
        val quantity = currentQuantity()
        binding.textQuantity.text = NumberFormat.getIntegerInstance().format(standingQuantity)
        binding.buttonPreview.isEnabled = item != null && (!item.isSeated || selectedSeats.isNotEmpty())
        binding.buttonContinue.isEnabled = quantity > 0
        binding.textSummary.text = when {
            item == null -> getString(R.string.booking_summary_empty)
            quantity == 0 -> getString(R.string.booking_summary_pick_seats)
            item.isSeated -> resources.getQuantityString(
                R.plurals.booking_summary_seats,
                quantity,
                quantity,
                getString(item.labelRes),
                selectedSeats.joinToString(SEAT_LIST_SEPARATOR) { it.label }
            )
            else -> resources.getQuantityString(
                R.plurals.booking_summary_standing,
                quantity,
                quantity,
                getString(item.labelRes)
            )
        }
        val total = if (item == null || quantity == 0) 0L else Pricing.total(item, concert.price, quantity)
        animateTotal(total)
    }

    private fun animateTotal(target: Long) {
        totalAnimator?.cancel()
        val start = displayedTotal
        totalAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = TOTAL_ANIMATION_MILLIS
            interpolator = FastOutSlowInInterpolator()
            addUpdateListener {
                val fraction = it.animatedValue as Float
                displayedTotal = start + ((target - start) * fraction).toLong()
                binding.textTotal.text = Formatters.rupiah(this@BookingActivity, displayedTotal)
            }
            start()
        }
    }

    private fun openPreview() {
        val item = section ?: return
        val seat = if (item.isSeated) selectedSeats.lastOrNull()?.label else null
        startActivity(SeatViewActivity.newIntent(this, item, seat))
    }

    private fun continueToCheckout() {
        val item = section ?: return
        val quantity = currentQuantity()
        if (quantity <= 0) return
        checkoutLauncher.launch(
            CheckoutActivity.newIntent(
                this,
                concert.id,
                item,
                selectedSeats.map { it.label },
                quantity
            )
        )
    }

    private fun Float.toPx(): Int = (this * resources.displayMetrics.density).toInt()

    companion object {
        private const val EXTRA_CONCERT_ID = "extra_concert_id"
        private const val STATE_SECTION = "state_section"
        private const val STATE_SEATS = "state_seats"
        private const val STATE_QUANTITY = "state_quantity"
        private const val SEAT_LIST_SEPARATOR = ", "
        private const val SUMMARY_SLIDE_DP = 120f
        private const val SUMMARY_DURATION_MILLIS = 450L
        private const val SUMMARY_DELAY_MILLIS = 300L
        private const val CARD_SLIDE_DP = 24f
        private const val CARD_BASE_DELAY_MILLIS = 350L
        private const val CARD_STAGGER_MILLIS = 80L
        private const val CARD_DURATION_MILLIS = 380L
        private const val SCROLL_OFFSET_DP = 12f
        private const val SCROLL_DELAY_MILLIS = 180L
        private const val SCROLL_DURATION_MILLIS = 650
        private const val QUANTITY_POP = 1.25f
        private const val QUANTITY_POP_MILLIS = 90L
        private const val TOTAL_ANIMATION_MILLIS = 450L

        fun newIntent(context: Context, concertId: Int): Intent =
            Intent(context, BookingActivity::class.java).putExtra(EXTRA_CONCERT_ID, concertId)
    }
}
