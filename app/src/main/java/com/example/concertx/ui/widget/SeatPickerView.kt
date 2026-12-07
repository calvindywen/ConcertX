package com.example.concertx.ui.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.example.concertx.R
import com.example.concertx.data.booking.Seat
import com.example.concertx.data.booking.SeatSection
import kotlin.math.min
import kotlin.math.sin

class SeatPickerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var onSelectionChanged: ((List<Seat>) -> Unit)? = null
    var onLimitReached: (() -> Unit)? = null
    var maxSelection = 6

    private val density = resources.displayMetrics.density
    private var section: SeatSection = SeatSection.VIP
    private var labels: List<List<String>> = emptyList()
    private var takenSeats: Set<String> = emptySet()
    private val selected = linkedSetOf<String>()
    private val popStartTimes = mutableMapOf<String, Long>()

    private val seatPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val seatStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
    }
    private val rowLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 11f * density
        color = ContextCompat.getColor(context, R.color.status_neutral)
    }
    private val stagePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stageTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 11f * density
        color = Color.WHITE
        isFakeBoldText = true
        letterSpacing = STAGE_LETTER_SPACING
    }
    private val takenColor = ContextCompat.getColor(context, R.color.seat_taken)
    private val stageLabel = context.getString(R.string.venue_stage)
    private val rect = RectF()

    private var seatSize = 0f
    private var gap = 0f
    private var leftInset = 0f
    private var topInset = 0f
    private var revealProgress = 1f

    private val revealAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = REVEAL_DURATION_MILLIS
        interpolator = FastOutSlowInInterpolator()
        addUpdateListener {
            revealProgress = it.animatedValue as Float
            invalidate()
        }
    }

    init {
        isClickable = true
    }

    fun bind(section: SeatSection, taken: Set<String>, preselected: Collection<String>) {
        this.section = section
        labels = (0 until section.rows).map { row -> (1..section.seatsPerRow).map { Seat(section, row, it).label } }
        takenSeats = taken
        selected.clear()
        selected.addAll(preselected.filter { it !in taken })
        contentDescription = context.getString(R.string.seat_picker_description, context.getString(section.labelRes))
        requestLayout()
        revealProgress = 0f
        revealAnimator.start()
        onSelectionChanged?.invoke(selectedSeats())
    }

    fun selectedSeats(): List<Seat> = selected.mapNotNull { Seat.parse(section, it) }

    override fun onDetachedFromWindow() {
        revealAnimator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val columns = section.seatsPerRow + 2
        val cell = min(MAX_CELL_DP * density, width / columns.toFloat())
        seatSize = cell * SEAT_FILL
        gap = cell - seatSize
        leftInset = (width - cell * section.seatsPerRow) / 2f + cell / 2f
        topInset = STAGE_HEIGHT_DP * density + STAGE_MARGIN_DP * density
        val height = topInset + section.rows * cell + gap
        setMeasuredDimension(width, height.toInt())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val sectionColor = ContextCompat.getColor(context, section.colorRes)
        drawStage(canvas, sectionColor)
        val cell = seatSize + gap
        val now = SystemClock.uptimeMillis()
        var animating = false
        for (row in 0 until section.rows) {
            val rowDelay = row / section.rows.toFloat() * REVEAL_SPREAD
            val rowProgress = ((revealProgress - rowDelay) / (1f - REVEAL_SPREAD)).coerceIn(0f, 1f)
            val top = topInset + row * cell
            canvas.drawText(
                Seat.rowLetter(row),
                leftInset - cell,
                top + seatSize / 2f + rowLabelPaint.textSize / 3f,
                rowLabelPaint
            )
            for (number in 1..section.seatsPerRow) {
                val label = labels[row][number - 1]
                val left = leftInset + (number - 1) * cell - cell / 2f + gap / 2f
                var scale = rowProgress
                val popStart = popStartTimes[label]
                if (popStart != null) {
                    val t = (now - popStart) / POP_DURATION_MILLIS.toFloat()
                    if (t < 1f) {
                        scale *= 1f + POP_OVERSHOOT * sin(t * Math.PI.toFloat())
                        animating = true
                    } else {
                        popStartTimes.remove(label)
                    }
                }
                drawSeat(canvas, left, top, scale, label, sectionColor)
            }
        }
        if (animating) postInvalidateOnAnimation()
    }

    private fun drawStage(canvas: Canvas, color: Int) {
        val stageHeight = STAGE_HEIGHT_DP * density
        val inset = width * STAGE_INSET_RATIO
        rect.set(inset, 0f, width - inset, stageHeight)
        stagePaint.color = ColorUtils.blendARGB(color, Color.BLACK, STAGE_DARKEN)
        canvas.drawRoundRect(rect, stageHeight / 2f, stageHeight / 2f, stagePaint)
        canvas.drawText(stageLabel, rect.centerX(), rect.centerY() + stageTextPaint.textSize / 3f, stageTextPaint)
    }

    private fun drawSeat(canvas: Canvas, left: Float, top: Float, scale: Float, label: String, color: Int) {
        if (scale <= 0f) return
        val half = seatSize / 2f * scale
        val cx = left + seatSize / 2f
        val cy = top + seatSize / 2f
        rect.set(cx - half, cy - half, cx + half, cy + half)
        val radius = seatSize * SEAT_CORNER_RATIO
        when (label) {
            in takenSeats -> {
                seatPaint.color = takenColor
                canvas.drawRoundRect(rect, radius, radius, seatPaint)
            }
            in selected -> {
                seatPaint.color = color
                canvas.drawRoundRect(rect, radius, radius, seatPaint)
            }
            else -> {
                seatPaint.color = ColorUtils.setAlphaComponent(color, AVAILABLE_FILL_ALPHA)
                canvas.drawRoundRect(rect, radius, radius, seatPaint)
                seatStrokePaint.color = color
                canvas.drawRoundRect(rect, radius, radius, seatStrokePaint)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_UP) return true
        val cell = seatSize + gap
        val row = ((event.y - topInset) / cell).toInt()
        val number = ((event.x - leftInset + cell / 2f) / cell).toInt() + 1
        if (event.y < topInset || row !in 0 until section.rows || number !in 1..section.seatsPerRow) return true
        val label = Seat(section, row, number).label
        if (label in takenSeats) return true
        performClick()
        if (label in selected) {
            selected.remove(label)
        } else {
            if (selected.size >= maxSelection) {
                onLimitReached?.invoke()
                return true
            }
            selected.add(label)
        }
        popStartTimes[label] = SystemClock.uptimeMillis()
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        invalidate()
        onSelectionChanged?.invoke(selectedSeats())
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    private companion object {
        const val MAX_CELL_DP = 34f
        const val SEAT_FILL = 0.8f
        const val SEAT_CORNER_RATIO = 0.28f
        const val STAGE_HEIGHT_DP = 26f
        const val STAGE_MARGIN_DP = 16f
        const val STAGE_INSET_RATIO = 0.18f
        const val STAGE_DARKEN = 0.35f
        const val STAGE_LETTER_SPACING = 0.3f
        const val AVAILABLE_FILL_ALPHA = 40
        const val REVEAL_DURATION_MILLIS = 650L
        const val REVEAL_SPREAD = 0.5f
        const val POP_DURATION_MILLIS = 260L
        const val POP_OVERSHOOT = 0.35f
    }
}
