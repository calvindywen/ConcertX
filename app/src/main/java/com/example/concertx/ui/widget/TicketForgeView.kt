package com.example.concertx.ui.widget

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import androidx.core.graphics.withSave
import androidx.core.graphics.withTranslation
import com.example.concertx.R
import kotlin.math.min
import kotlin.random.Random

class TicketForgeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val primary = ContextCompat.getColor(context, R.color.brand_primary)
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = OUTLINE_WIDTH_DP * density
        strokeJoin = Paint.Join.ROUND
        color = primary
    }
    private val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.forge_paper)
    }
    private val perforationPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        color = ContextCompat.getColor(context, R.color.forge_ink)
        pathEffect = DashPathEffect(floatArrayOf(4f * density, 4f * density), 0f)
    }
    private val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = ContextCompat.getColor(context, R.color.forge_ink)
    }
    private val penPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primary }
    private val qrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.venue_night)
    }
    private val stampColor = ContextCompat.getColor(context, R.color.status_success)
    private val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        color = stampColor
    }
    private val stampTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = stampColor
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.12f
    }
    private val printerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.printer_body)
    }
    private val slotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.printer_slot)
    }
    private val ledPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val ticket = RectF()
    private val printer = RectF()
    private val slot = RectF()
    private val stampRect = RectF()
    private val outlinePath = Path()
    private val partialPath = Path()
    private val outlineMeasure = PathMeasure()
    private var outlineLength = 0f
    private val scribbles = mutableListOf<Path>()
    private val scribbleMeasures = mutableListOf<PathMeasure>()
    private val scribbleWidths = mutableListOf<Float>()
    private val qrCells = mutableListOf<RectF>()
    private var perforationX = 0f
    private val penHead = FloatArray(2)

    private var progress = 0f
    private var printOffset = 0f
    private var stampText = ""
    private var lastQrCount = 0
    private var animator: ValueAnimator? = null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun reset() {
        animator?.cancel()
        progress = 0f
        printOffset = 0f
        stampText = ""
        lastQrCount = 0
        invalidate()
    }

    fun build(duration: Long, onEnd: () -> Unit) {
        runTo(QR_END, duration, LinearInterpolator(), onEnd)
    }

    fun stamp(text: String, onEnd: () -> Unit) {
        stampText = text
        runTo(1f, STAMP_MILLIS, LinearInterpolator()) {
            performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            onEnd()
        }
    }

    fun print(onEnd: () -> Unit) {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = PRINT_MILLIS
            interpolator = AccelerateInterpolator()
            addUpdateListener {
                printOffset = it.animatedValue as Float
                invalidate()
            }
            addListener(completion(onEnd))
            start()
        }
    }

    private fun runTo(target: Float, duration: Long, easing: android.animation.TimeInterpolator, onEnd: () -> Unit) {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(progress, target).apply {
            this.duration = duration
            interpolator = easing
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            addListener(completion(onEnd))
            start()
        }
    }

    private fun completion(onEnd: () -> Unit) = object : AnimatorListenerAdapter() {
        private var cancelled = false
        override fun onAnimationCancel(animation: Animator) {
            cancelled = true
        }

        override fun onAnimationEnd(animation: Animator) {
            if (!cancelled) onEnd()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val pad = PADDING_DP * density
        val ticketHeight = (width - pad * 2) * TICKET_RATIO
        val height = pad + ticketHeight + GAP_DP * density + PRINTER_HEIGHT_DP * density + pad
        setMeasuredDimension(width, height.toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val pad = PADDING_DP * density
        val ticketHeight = (w - pad * 2) * TICKET_RATIO
        ticket.set(pad + SIDE_INSET_DP * density, pad, w - pad - SIDE_INSET_DP * density, pad + ticketHeight)
        printer.set(pad, ticket.bottom + GAP_DP * density, w - pad, ticket.bottom + (GAP_DP + PRINTER_HEIGHT_DP) * density)
        slot.set(ticket.left - 6f * density, printer.top + 6f * density, ticket.right + 6f * density, printer.top + 11f * density)
        shadowPaint.shader = LinearGradient(
            0f, slot.top - SHADOW_DP * density, 0f, slot.top,
            android.graphics.Color.TRANSPARENT,
            ContextCompat.getColor(context, R.color.printer_slot),
            Shader.TileMode.CLAMP
        )
        perforationX = ticket.left + ticket.width() * STUB_SPLIT
        buildOutline()
        buildScribbles()
        buildQr()
        stampTextPaint.textSize = ticket.height() * STAMP_TEXT_RATIO
    }

    private fun buildOutline() {
        val radius = CORNER_DP * density
        val notch = NOTCH_DP * density
        outlinePath.reset()
        outlinePath.moveTo(ticket.left + radius, ticket.top)
        outlinePath.lineTo(perforationX - notch, ticket.top)
        outlinePath.arcTo(perforationX - notch, ticket.top - notch, perforationX + notch, ticket.top + notch, 180f, -180f, false)
        outlinePath.lineTo(ticket.right - radius, ticket.top)
        outlinePath.quadTo(ticket.right, ticket.top, ticket.right, ticket.top + radius)
        outlinePath.lineTo(ticket.right, ticket.bottom - radius)
        outlinePath.quadTo(ticket.right, ticket.bottom, ticket.right - radius, ticket.bottom)
        outlinePath.lineTo(perforationX + notch, ticket.bottom)
        outlinePath.arcTo(perforationX - notch, ticket.bottom - notch, perforationX + notch, ticket.bottom + notch, 0f, -180f, false)
        outlinePath.lineTo(ticket.left + radius, ticket.bottom)
        outlinePath.quadTo(ticket.left, ticket.bottom, ticket.left, ticket.bottom - radius)
        outlinePath.lineTo(ticket.left, ticket.top + radius)
        outlinePath.quadTo(ticket.left, ticket.top, ticket.left + radius, ticket.top)
        outlinePath.close()
        outlineMeasure.setPath(outlinePath, false)
        outlineLength = outlineMeasure.length
    }

    private fun buildScribbles() {
        scribbles.clear()
        scribbleMeasures.clear()
        scribbleWidths.clear()
        val random = Random(SCRIBBLE_SEED)
        val left = ticket.left + ticket.width() * 0.07f
        val maxWidth = perforationX - left - ticket.width() * 0.06f
        val step = SCRIBBLE_STEP_DP * density
        SCRIBBLE_LINES.forEachIndexed { index, line ->
            val y = ticket.top + ticket.height() * line
            val amplitude = (if (index == 0) 3.2f else 2.2f) * density
            val end = left + maxWidth * (0.55f + random.nextFloat() * 0.4f)
            val path = Path().apply { moveTo(left, y) }
            var x = left
            var up = true
            while (x < end) {
                val nextX = (x + step).coerceAtMost(end)
                val wobble = (random.nextFloat() - 0.5f) * amplitude * 0.6f
                path.quadTo((x + nextX) / 2f, y + (if (up) -amplitude else amplitude) + wobble, nextX, y + wobble / 2f)
                x = nextX
                up = !up
            }
            scribbles += path
            scribbleMeasures += PathMeasure(path, false)
            scribbleWidths += (if (index == 0) 4.5f else 2.6f) * density
        }
    }

    private fun buildQr() {
        qrCells.clear()
        val stubWidth = ticket.right - perforationX
        val size = min(stubWidth, ticket.height()) * QR_RATIO
        val cell = size / QR_GRID
        val left = perforationX + (stubWidth - size) / 2f
        val top = ticket.top + (ticket.height() - size) / 2f
        val random = Random(QR_SEED)
        for (row in 0 until QR_GRID) {
            for (column in 0 until QR_GRID) {
                if (isFinder(row, column) || (!inFinderZone(row, column) && random.nextBoolean())) {
                    val x = left + column * cell
                    val y = top + row * cell
                    qrCells += RectF(x, y, x + cell, y + cell)
                }
            }
        }
    }

    private fun inFinderZone(row: Int, column: Int): Boolean {
        val far = QR_GRID - FINDER
        return (row < FINDER + 1 && column < FINDER + 1) ||
            (row < FINDER + 1 && column >= far - 1) ||
            (row >= far - 1 && column < FINDER + 1)
    }

    private fun isFinder(row: Int, column: Int): Boolean {
        val far = QR_GRID - FINDER
        return (row < FINDER && column < FINDER) ||
            (row < FINDER && column >= far) ||
            (row >= far && column < FINDER)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRoundRect(printer, PRINTER_RADIUS_DP * density, PRINTER_RADIUS_DP * density, printerPaint)
        canvas.drawRect(slot.left, slot.top - SHADOW_DP * density, slot.right, slot.top, shadowPaint)
        canvas.drawRoundRect(slot, 3f * density, 3f * density, slotPaint)
        val printing = printOffset > 0f && printOffset < 1f
        ledPaint.color = ContextCompat.getColor(
            context,
            if (printing || progress in 0.01f..0.999f) R.color.status_success else R.color.status_warning
        )
        canvas.drawCircle(printer.right - 14f * density, printer.bottom - 10f * density, 3.5f * density, ledPaint)

        val travel = slot.top - ticket.top
        canvas.withSave {
            clipRect(0f, 0f, width.toFloat(), slot.top + slot.height() / 2f)
            withTranslation(0f, travel * printOffset) {
                drawTicket(this)
            }
        }
    }

    private fun drawTicket(canvas: Canvas) {
        val outlineT = phase(0f, OUTLINE_END)
        val paperAlpha = phase(OUTLINE_END * 0.7f, OUTLINE_END + 0.06f)
        if (paperAlpha > 0f) {
            paperPaint.alpha = (paperAlpha * 255).toInt()
            canvas.drawPath(outlinePath, paperPaint)
        }
        if (outlineT > 0f) {
            partialPath.reset()
            outlineMeasure.getSegment(0f, outlineLength * outlineT, partialPath, true)
            canvas.drawPath(partialPath, outlinePaint)
        }
        if (progress > OUTLINE_END) {
            perforationPaint.alpha = (phase(OUTLINE_END, OUTLINE_END + 0.05f) * 255).toInt()
            val notch = NOTCH_DP * density
            canvas.drawLine(perforationX, ticket.top + notch, perforationX, ticket.bottom - notch, perforationPaint)
        }
        val lineSpan = (SCRIBBLE_END - OUTLINE_END) / scribbles.size
        scribbles.forEachIndexed { index, _ ->
            val start = OUTLINE_END + index * lineSpan
            val t = phase(start, start + lineSpan)
            if (t <= 0f) return@forEachIndexed
            val measure = scribbleMeasures[index]
            partialPath.reset()
            measure.getSegment(0f, measure.length * t, partialPath, true)
            inkPaint.strokeWidth = scribbleWidths[index]
            inkPaint.color = if (index == 0) primary else ContextCompat.getColor(context, R.color.forge_ink)
            canvas.drawPath(partialPath, inkPaint)
            if (t < 1f) {
                measure.getPosTan(measure.length * t, penHead, null)
                canvas.drawCircle(penHead[0], penHead[1], PEN_RADIUS_DP * density, penPaint)
            }
        }
        val qrT = phase(SCRIBBLE_END, QR_END)
        if (qrT > 0f) {
            val visible = qrT * qrCells.size
            val count = visible.toInt().coerceAtMost(qrCells.size)
            if (count / QR_TICK_EVERY != lastQrCount / QR_TICK_EVERY) {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
            lastQrCount = count
            for (index in 0 until min(qrCells.size, count + 1)) {
                val rect = qrCells[index]
                val scale = (visible - index).coerceIn(0f, 1f)
                if (scale <= 0f) continue
                val inset = rect.width() * (1f - scale) / 2f
                canvas.drawRect(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset, qrPaint)
            }
        }
        val stampT = phase(QR_END, 1f)
        if (stampT > 0f && stampText.isNotEmpty()) {
            val eased = 1f - (1f - stampT) * (1f - stampT)
            val scale = STAMP_START_SCALE - (STAMP_START_SCALE - 1f) * eased
            val cx = ticket.left + (perforationX - ticket.left) * 0.5f
            val cy = ticket.centerY()
            val halfWidth = stampTextPaint.measureText(stampText) / 2f + 12f * density
            val halfHeight = stampTextPaint.textSize * 0.85f
            stampRect.set(cx - halfWidth, cy - halfHeight, cx + halfWidth, cy + halfHeight)
            stampPaint.alpha = (stampT * 255).toInt()
            stampTextPaint.alpha = stampPaint.alpha
            canvas.withSave {
                rotate(STAMP_ROTATION, cx, cy)
                scale(scale, scale, cx, cy)
                drawRoundRect(stampRect, 6f * density, 6f * density, stampPaint)
                drawText(stampText, cx, cy + stampTextPaint.textSize * 0.35f, stampTextPaint)
            }
        }
    }

    private fun phase(start: Float, end: Float): Float = ((progress - start) / (end - start)).coerceIn(0f, 1f)

    private companion object {
        const val OUTLINE_END = 0.2f
        const val SCRIBBLE_END = 0.55f
        const val QR_END = 0.85f
        const val STAMP_MILLIS = 420L
        const val PRINT_MILLIS = 750L
        const val PADDING_DP = 8f
        const val SIDE_INSET_DP = 14f
        const val GAP_DP = 14f
        const val PRINTER_HEIGHT_DP = 30f
        const val PRINTER_RADIUS_DP = 10f
        const val SHADOW_DP = 10f
        const val TICKET_RATIO = 0.42f
        const val STUB_SPLIT = 0.66f
        const val CORNER_DP = 10f
        const val NOTCH_DP = 8f
        const val OUTLINE_WIDTH_DP = 2.5f
        const val SCRIBBLE_STEP_DP = 7f
        const val SCRIBBLE_SEED = 11
        const val PEN_RADIUS_DP = 4f
        const val QR_GRID = 9
        const val FINDER = 3
        const val QR_SEED = 5
        const val QR_RATIO = 0.7f
        const val QR_TICK_EVERY = 6
        const val STAMP_TEXT_RATIO = 0.2f
        const val STAMP_START_SCALE = 2.4f
        const val STAMP_ROTATION = -12f
        val SCRIBBLE_LINES = floatArrayOf(0.26f, 0.48f, 0.64f, 0.8f)
    }
}
