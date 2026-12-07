package com.example.concertx.ui.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.example.concertx.R
import kotlin.math.min

class ScanFrameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.scan_overlay)
    }
    private val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f * density
        strokeCap = Paint.Cap.ROUND
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lineMatrix = Matrix()
    private val frame = RectF()
    private val scrimPath = Path()
    private var lineProgress = 0f
    private var accentColor = ContextCompat.getColor(context, R.color.section_cat2)

    private val lineAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = SWEEP_MILLIS
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
        interpolator = AccelerateDecelerateInterpolator()
        addUpdateListener {
            lineProgress = it.animatedValue as Float
            invalidate()
        }
    }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun setAccent(color: Int) {
        accentColor = color
        updateLineShader()
        invalidate()
    }

    private fun updateLineShader() {
        val glow = LINE_GLOW_DP * density
        linePaint.shader = LinearGradient(
            0f, -glow, 0f, glow,
            intArrayOf(Color.TRANSPARENT, ColorUtils.setAlphaComponent(accentColor, LINE_ALPHA), Color.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP
        )
    }

    fun setScanning(scanning: Boolean) {
        if (scanning && !lineAnimator.isStarted) lineAnimator.start()
        if (!scanning) lineAnimator.pause() else lineAnimator.resume()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        lineAnimator.start()
    }

    override fun onDetachedFromWindow() {
        lineAnimator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val size = min(w, h) * FRAME_RATIO
        val left = (w - size) / 2f
        val top = (h - size) / 2f - h * FRAME_RAISE
        frame.set(left, top, left + size, top + size)
        scrimPath.reset()
        scrimPath.fillType = Path.FillType.EVEN_ODD
        scrimPath.addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
        scrimPath.addRoundRect(frame, CORNER_RADIUS_DP * density, CORNER_RADIUS_DP * density, Path.Direction.CW)
        updateLineShader()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawPath(scrimPath, scrimPaint)
        cornerPaint.color = accentColor
        val arm = frame.width() * ARM_RATIO
        drawCorner(canvas, frame.left, frame.top, arm, arm)
        drawCorner(canvas, frame.right, frame.top, -arm, arm)
        drawCorner(canvas, frame.left, frame.bottom, arm, -arm)
        drawCorner(canvas, frame.right, frame.bottom, -arm, -arm)
        val y = frame.top + frame.height() * lineProgress
        val glow = LINE_GLOW_DP * density
        lineMatrix.setTranslate(0f, y)
        linePaint.shader?.setLocalMatrix(lineMatrix)
        canvas.drawRect(frame.left + arm / 3f, y - glow, frame.right - arm / 3f, y + glow, linePaint)
    }

    private fun drawCorner(canvas: Canvas, x: Float, y: Float, dx: Float, dy: Float) {
        canvas.drawLine(x, y, x + dx, y, cornerPaint)
        canvas.drawLine(x, y, x, y + dy, cornerPaint)
    }

    private companion object {
        const val FRAME_RATIO = 0.68f
        const val FRAME_RAISE = 0.08f
        const val ARM_RATIO = 0.16f
        const val CORNER_RADIUS_DP = 18f
        const val LINE_GLOW_DP = 10f
        const val LINE_ALPHA = 200
        const val SWEEP_MILLIS = 1600L
    }
}
