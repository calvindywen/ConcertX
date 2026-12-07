package com.example.concertx.ui.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import com.example.concertx.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class EqualizerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bar = RectF()
    private var phase = 0f
    private val animator = ValueAnimator.ofFloat(0f, (2 * PI).toFloat()).apply {
        duration = CYCLE_MILLIS
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            phase = it.animatedValue as Float
            invalidate()
        }
    }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator.start()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        paint.shader = LinearGradient(
            0f, h.toFloat(), 0f, 0f,
            ContextCompat.getColor(context, R.color.section_cat1),
            ContextCompat.getColor(context, R.color.section_festival),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val slot = width / BAR_COUNT.toFloat()
        val barWidth = slot * BAR_FILL
        val radius = barWidth / 2f
        for (index in 0 until BAR_COUNT) {
            val wave = abs(sin(phase * SPEEDS[index] + index * PHASE_STEP))
            val level = MIN_LEVEL + (1f - MIN_LEVEL) * wave
            val left = index * slot + (slot - barWidth) / 2f
            bar.set(left, height * (1f - level), left + barWidth, height.toFloat())
            canvas.drawRoundRect(bar, radius, radius, paint)
        }
    }

    private companion object {
        const val BAR_COUNT = 5
        const val BAR_FILL = 0.6f
        const val MIN_LEVEL = 0.18f
        const val PHASE_STEP = 0.9f
        const val CYCLE_MILLIS = 2400L
        val SPEEDS = floatArrayOf(1f, 2f, 1f, 3f, 2f)
    }
}
