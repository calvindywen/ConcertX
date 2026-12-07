package com.example.concertx.ui.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.example.concertx.R
import kotlin.math.PI
import kotlin.math.sin

class StageLightsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val beam = Path()
    private val colors = intArrayOf(
        ContextCompat.getColor(context, R.color.section_cat1),
        ContextCompat.getColor(context, R.color.section_festival),
        ContextCompat.getColor(context, R.color.section_cat2),
        ContextCompat.getColor(context, R.color.section_vip)
    )
    private var time = 0f
    var intensity = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    private val animator = ValueAnimator.ofFloat(0f, (2 * PI).toFloat()).apply {
        duration = CYCLE_MILLIS
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            time = it.animatedValue as Float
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
        glowPaint.shader = RadialGradient(
            w / 2f, h / 2f, maxOf(w, h) * GLOW_RADIUS,
            ColorUtils.setAlphaComponent(colors[0], GLOW_ALPHA),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (intensity <= 0f) return
        val w = width.toFloat()
        val h = height.toFloat()
        glowPaint.alpha = (intensity * 255).toInt()
        canvas.drawRect(0f, 0f, w, h, glowPaint)
        colors.forEachIndexed { index, color ->
            val originX = w * (index + 0.5f) / colors.size
            val sway = sin(time * SWAY_SPEEDS[index] + index) * w * SWAY_RANGE
            val targetX = w / 2f + sway + (originX - w / 2f) * SPREAD
            val half = w * BEAM_HALF_WIDTH
            beam.reset()
            beam.moveTo(originX - BEAM_ORIGIN_WIDTH, 0f)
            beam.lineTo(originX + BEAM_ORIGIN_WIDTH, 0f)
            beam.lineTo(targetX + half, h)
            beam.lineTo(targetX - half, h)
            beam.close()
            beamPaint.color = ColorUtils.setAlphaComponent(color, (BEAM_ALPHA * intensity).toInt())
            canvas.drawPath(beam, beamPaint)
        }
    }

    private companion object {
        const val CYCLE_MILLIS = 6000L
        const val GLOW_RADIUS = 0.55f
        const val GLOW_ALPHA = 110
        const val SWAY_RANGE = 0.28f
        const val SPREAD = 0.4f
        const val BEAM_HALF_WIDTH = 0.16f
        const val BEAM_ORIGIN_WIDTH = 6f
        const val BEAM_ALPHA = 46
        val SWAY_SPEEDS = floatArrayOf(1f, 2f, 1f, 2f)
    }
}
