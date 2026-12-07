package com.example.concertx.ui.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.example.concertx.R

class PrinterSlotView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.printer_body)
    }
    private val slotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.printer_slot)
    }
    private val lipPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ledPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val body = RectF()
    private val slot = RectF()
    private var ledOn = true
    private val ledColor = ContextCompat.getColor(context, R.color.status_success)
    private val ledOffColor = ContextCompat.getColor(context, R.color.printer_slot)

    private val blinker = ValueAnimator.ofInt(0, 1).apply {
        duration = BLINK_MILLIS
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener {
            val on = it.animatedFraction < 0.5f
            if (on != ledOn) {
                ledOn = on
                invalidate()
            }
        }
    }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun setPrinting(printing: Boolean) {
        if (printing) {
            if (!blinker.isStarted) blinker.start()
        } else {
            blinker.cancel()
            ledOn = true
            invalidate()
        }
    }

    override fun onDetachedFromWindow() {
        blinker.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val side = SIDE_DP * density
        body.set(side, 0f, w - side, h + CORNER_DP * density)
        slot.set(side + SLOT_INSET_DP * density, SLOT_TOP_DP * density, w - side - SLOT_INSET_DP * density, (SLOT_TOP_DP + SLOT_HEIGHT_DP) * density)
        lipPaint.shader = LinearGradient(
            0f, slot.bottom, 0f, slot.bottom + LIP_DP * density,
            Color.argb(LIP_ALPHA, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRoundRect(body, CORNER_DP * density, CORNER_DP * density, bodyPaint)
        canvas.drawRoundRect(slot, SLOT_HEIGHT_DP * density / 2f, SLOT_HEIGHT_DP * density / 2f, slotPaint)
        canvas.drawRect(slot.left, slot.bottom, slot.right, slot.bottom + LIP_DP * density, lipPaint)
        ledPaint.color = if (ledOn) ledColor else ledOffColor
        canvas.drawCircle(body.right - LED_OFFSET_DP * density, height - LED_OFFSET_DP * density, LED_RADIUS_DP * density, ledPaint)
    }

    private companion object {
        const val SIDE_DP = 8f
        const val CORNER_DP = 18f
        const val SLOT_INSET_DP = 10f
        const val SLOT_TOP_DP = 10f
        const val SLOT_HEIGHT_DP = 7f
        const val LIP_DP = 8f
        const val LIP_ALPHA = 36
        const val LED_OFFSET_DP = 18f
        const val LED_RADIUS_DP = 4f
        const val BLINK_MILLIS = 420L
    }
}
