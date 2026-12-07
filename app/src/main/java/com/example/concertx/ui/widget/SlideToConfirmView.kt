package com.example.concertx.ui.widget

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.util.AttributeSet
import android.util.TypedValue
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.example.concertx.R
import kotlin.math.sin

class SlideToConfirmView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var text: CharSequence = ""
        set(value) {
            field = value
            contentDescription = value
            invalidate()
        }

    var onConfirmed: (() -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val primary = ContextCompat.getColor(context, R.color.brand_primary)
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.brand_primary_container)
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primary }
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.white)
    }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = primary
    }
    private val chevronPaint = Paint(arrowPaint).apply { strokeWidth = 2.5f * density }
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.brand_on_primary_container)
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, TEXT_SP, resources.displayMetrics)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val track = RectF()
    private val fill = RectF()
    private val arrow = Path()
    private val chevron = Path()

    private var progress = 0f
    private var dragging = false
    private var touchOffset = 0f
    private var confirmed = false
    private var hintPhase = 0f
    private var settleAnimator: ValueAnimator? = null
    private val hintAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = HINT_MILLIS
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            hintPhase = it.animatedValue as Float
            if (!dragging && progress == 0f) invalidate()
        }
    }

    init {
        isClickable = true
        isFocusable = true
    }

    fun reset() {
        settleAnimator?.cancel()
        confirmed = false
        progress = 0f
        invalidate()
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        alpha = if (enabled) 1f else DISABLED_ALPHA
        if (!enabled) reset()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        hintAnimator.start()
    }

    override fun onDetachedFromWindow() {
        hintAnimator.cancel()
        settleAnimator?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (HEIGHT_DP * density).toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        track.set(0f, 0f, w.toFloat(), h.toFloat())
    }

    private fun thumbRadius(): Float = height / 2f - THUMB_INSET_DP * density

    private fun range(): Float = width - height.toFloat()

    private fun thumbCenterX(): Float = height / 2f + range() * progress

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled || confirmed) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val cx = thumbCenterX()
                if (event.x > cx + thumbRadius() * TOUCH_SLOP_FACTOR) return false
                settleAnimator?.cancel()
                dragging = true
                touchOffset = event.x - cx
                parent?.requestDisallowInterceptTouchEvent(true)
                performHapticFeedback(HapticFeedbackConstants.GESTURE_START)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging) return false
                val previous = progress
                progress = ((event.x - touchOffset - height / 2f) / range()).coerceIn(0f, 1f)
                if (previous < CONFIRM_THRESHOLD && progress >= CONFIRM_THRESHOLD) {
                    performHapticFeedback(HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!dragging) return false
                dragging = false
                if (event.actionMasked == MotionEvent.ACTION_UP && progress >= CONFIRM_THRESHOLD) {
                    settleTo(1f) { performClick() }
                } else {
                    settleTo(0f, OvershootInterpolator(SPRING_TENSION), null)
                }
                return true
            }
        }
        return false
    }

    override fun performClick(): Boolean {
        val handled = super.performClick()
        if (!isEnabled || confirmed) return handled
        confirmed = true
        if (progress < 1f) settleTo(1f, onEnd = null)
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onConfirmed?.invoke()
        return true
    }

    private fun settleTo(
        target: Float,
        easing: android.animation.TimeInterpolator = FastOutSlowInInterpolator(),
        onEnd: (() -> Unit)?
    ) {
        settleAnimator?.cancel()
        settleAnimator = ValueAnimator.ofFloat(progress, target).apply {
            duration = SETTLE_MILLIS
            interpolator = easing
            addUpdateListener {
                progress = (it.animatedValue as Float).coerceIn(0f, 1f)
                invalidate()
            }
            if (onEnd != null) {
                addListener(object : AnimatorListenerAdapter() {
                    private var cancelled = false
                    override fun onAnimationCancel(animation: Animator) {
                        cancelled = true
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        if (!cancelled) onEnd()
                    }
                })
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radius = height / 2f
        canvas.drawRoundRect(track, radius, radius, trackPaint)
        val cx = thumbCenterX()
        fill.set(0f, 0f, cx + radius, height.toFloat())
        fillPaint.color = ColorUtils.blendARGB(primary, ContextCompat.getColor(context, R.color.status_success), progress * progress)
        canvas.drawRoundRect(fill, radius, radius, fillPaint)

        val label = TextUtils.ellipsize(text, textPaint, width - height * 2.2f, TextUtils.TruncateAt.END)
        textPaint.alpha = ((1f - progress * TEXT_FADE).coerceIn(0f, 1f) * 255).toInt()
        val textX = height + (width - height) / 2f
        canvas.drawText(label, 0, label.length, textX, height / 2f - (textPaint.descent() + textPaint.ascent()) / 2f, textPaint)

        if (progress == 0f && isEnabled) drawHintChevrons(canvas, cx)

        canvas.drawCircle(cx, height / 2f, thumbRadius(), thumbPaint)
        val size = thumbRadius() * ARROW_RATIO
        arrow.reset()
        if (confirmed) {
            arrow.moveTo(cx - size, height / 2f)
            arrow.lineTo(cx - size * 0.25f, height / 2f + size * 0.7f)
            arrow.lineTo(cx + size, height / 2f - size * 0.6f)
        } else {
            arrow.moveTo(cx - size, height / 2f)
            arrow.lineTo(cx + size, height / 2f)
            arrow.moveTo(cx + size * 0.2f, height / 2f - size * 0.8f)
            arrow.lineTo(cx + size, height / 2f)
            arrow.lineTo(cx + size * 0.2f, height / 2f + size * 0.8f)
        }
        canvas.drawPath(arrow, arrowPaint)
    }

    private fun drawHintChevrons(canvas: Canvas, thumbX: Float) {
        val start = thumbX + thumbRadius() + CHEVRON_GAP_DP * density
        val size = CHEVRON_DP * density
        for (index in 0 until CHEVRON_COUNT) {
            val wave = sin(((hintPhase - index * CHEVRON_DELAY) * Math.PI * 2).toFloat())
            chevronPaint.alpha = (CHEVRON_MIN_ALPHA + (255 - CHEVRON_MIN_ALPHA) * ((wave + 1f) / 2f)).toInt()
            val x = start + index * size * 1.2f
            chevron.reset()
            chevron.moveTo(x, height / 2f - size / 2f)
            chevron.lineTo(x + size / 2f, height / 2f)
            chevron.lineTo(x, height / 2f + size / 2f)
            canvas.drawPath(chevron, chevronPaint)
        }
    }

    private companion object {
        const val HEIGHT_DP = 60f
        const val THUMB_INSET_DP = 5f
        const val TEXT_SP = 15f
        const val TEXT_FADE = 1.6f
        const val ARROW_RATIO = 0.42f
        const val CONFIRM_THRESHOLD = 0.85f
        const val TOUCH_SLOP_FACTOR = 1.6f
        const val SPRING_TENSION = 2.5f
        const val SETTLE_MILLIS = 320L
        const val HINT_MILLIS = 1400L
        const val CHEVRON_COUNT = 3
        const val CHEVRON_DP = 9f
        const val CHEVRON_GAP_DP = 10f
        const val CHEVRON_DELAY = 0.18f
        const val CHEVRON_MIN_ALPHA = 40
        const val DISABLED_ALPHA = 0.45f
    }
}
