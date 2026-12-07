package com.example.concertx.ui.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import androidx.core.graphics.withRotation
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import com.example.concertx.R
import kotlin.random.Random

class ConfettiView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private class Piece(
        val startX: Float,
        val startY: Float,
        val velocityX: Float,
        val velocityY: Float,
        val spin: Float,
        val size: Float,
        val color: Int
    )

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val colors = listOf(
        R.color.section_vip,
        R.color.section_festival,
        R.color.section_cat1,
        R.color.section_cat2,
        R.color.status_success
    ).map { ContextCompat.getColor(context, it) }
    private var pieces: List<Piece> = emptyList()
    private var elapsed = 0f

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = DURATION_MILLIS
        interpolator = LinearInterpolator()
        addUpdateListener {
            elapsed = it.animatedValue as Float * DURATION_MILLIS / MILLIS_PER_SECOND
            invalidate()
        }
    }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun burst() {
        if (width == 0) {
            post { burst() }
            return
        }
        val random = Random(System.nanoTime())
        pieces = List(PIECE_COUNT) {
            Piece(
                startX = width / 2f + random.nextFloat() * width * 0.2f - width * 0.1f,
                startY = height * 0.35f,
                velocityX = (random.nextFloat() - 0.5f) * width * 1.4f,
                velocityY = -(0.6f + random.nextFloat()) * height * 0.9f,
                spin = (random.nextFloat() - 0.5f) * 900f,
                size = (5f + random.nextFloat() * 6f) * density,
                color = colors[random.nextInt(colors.size)]
            )
        }
        animator.cancel()
        animator.start()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!animator.isRunning) return
        val gravity = height * GRAVITY_FACTOR
        val fade = (1f - (elapsed / (DURATION_MILLIS / MILLIS_PER_SECOND))).coerceIn(0f, 1f)
        pieces.forEach { piece ->
            val x = piece.startX + piece.velocityX * elapsed
            val y = piece.startY + piece.velocityY * elapsed + gravity * elapsed * elapsed / 2f
            paint.color = piece.color
            paint.alpha = (255 * fade).toInt()
            canvas.withRotation(piece.spin * elapsed, x, y) {
                drawRect(x - piece.size / 2f, y - piece.size / 4f, x + piece.size / 2f, y + piece.size / 4f, paint)
            }
        }
    }

    private companion object {
        const val PIECE_COUNT = 90
        const val DURATION_MILLIS = 2600L
        const val MILLIS_PER_SECOND = 1000f
        const val GRAVITY_FACTOR = 1.6f
    }
}
