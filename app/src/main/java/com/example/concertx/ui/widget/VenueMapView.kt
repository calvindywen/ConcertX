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
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils

import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.example.concertx.R
import com.example.concertx.data.booking.SeatSection
import com.example.concertx.data.booking.VenueLayout
import kotlin.math.min
import kotlin.math.sin

class VenueMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var onSectionSelected: ((SeatSection) -> Unit)? = null

    var selectedSection: SeatSection? = null
        set(value) {
            field = value
            invalidate()
        }

    private val density = resources.displayMetrics.density
    private val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        color = Color.WHITE
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        textSize = 12f * density
    }
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.venue_night)
    }
    private val floorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.venue_floor)
    }
    private val stagePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val standPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorUtils.setAlphaComponent(Color.WHITE, 28)
    }
    private val stageGlowColor = ContextCompat.getColor(context, R.color.venue_stage_glow)
    private val stageLabel = context.getString(R.string.venue_stage)
    private val sectionColors = SeatSection.entries.associateWith { ContextCompat.getColor(context, it.colorRes) }
    private val sectionLabels = SeatSection.entries.associateWith { context.getString(it.labelRes) }
    private val rect = RectF()
    private val cornerRadius = 8f * density

    private var scale = 1f
    private var offsetX = 0f
    private var offsetY = 0f
    private var introProgress = 0f
    private var pulse = 0f

    private val introAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = INTRO_DURATION_MILLIS
        interpolator = FastOutSlowInInterpolator()
        addUpdateListener {
            introProgress = it.animatedValue as Float
            invalidate()
        }
    }

    private val pulseAnimator = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat()).apply {
        duration = PULSE_DURATION_MILLIS
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            pulse = it.animatedValue as Float
            invalidate()
        }
    }

    init {
        isClickable = true
        contentDescription = context.getString(R.string.venue_map_description)
    }

    fun playIntro() {
        introProgress = 0f
        introAnimator.start()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        pulseAnimator.start()
        if (introProgress == 0f) playIntro()
    }

    override fun onDetachedFromWindow() {
        pulseAnimator.cancel()
        introAnimator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val worldWidth = VenueLayout.MAX_X - VenueLayout.MIN_X
        val worldHeight = VenueLayout.MAX_Z - VenueLayout.MIN_Z
        val padding = 8f * density
        scale = min((w - padding * 2) / worldWidth, (h - padding * 2) / worldHeight)
        offsetX = (w - worldWidth * scale) / 2f - VenueLayout.MIN_X * scale
        offsetY = (h - worldHeight * scale) / 2f - VenueLayout.MIN_Z * scale
        stagePaint.shader = LinearGradient(
            0f, mapY(VenueLayout.STAGE.minZ), 0f, mapY(VenueLayout.STAGE.maxZ),
            Color.BLACK, stageGlowColor, Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(rect, cornerRadius * 2, cornerRadius * 2, backgroundPaint)
        mapArea(VenueLayout.MIN_X + 1f, VenueLayout.MIN_Z + 0.5f, VenueLayout.MAX_X - 1f, VenueLayout.MAX_Z - 0.5f)
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, floorPaint)

        drawStands(canvas)
        drawStage(canvas)
        SeatSection.entries.forEachIndexed { index, section -> drawSection(canvas, section, index) }
    }

    private fun drawStands(canvas: Canvas) {
        mapArea(-26f, 4f, -18f, 38f)
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, standPaint)
        mapArea(18f, 4f, 26f, 38f)
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, standPaint)
    }

    private fun drawStage(canvas: Canvas) {
        val glow = 0.5f + 0.5f * sin(pulse)
        glowPaint.color = ColorUtils.setAlphaComponent(stageGlowColor, (60 + 90 * glow).toInt())
        val stage = VenueLayout.STAGE
        mapArea(stage.minX - 2f, stage.minZ - 1f, stage.maxX + 2f, stage.maxZ + 2.5f * glow + 1f)
        canvas.drawRoundRect(rect, cornerRadius * 2, cornerRadius * 2, glowPaint)
        mapArea(stage.minX, stage.minZ, stage.maxX, stage.maxZ)
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, stagePaint)
        canvas.drawText(stageLabel, rect.centerX(), rect.centerY() + labelPaint.textSize / 3f, labelPaint)
    }

    private fun drawSection(canvas: Canvas, section: SeatSection, index: Int) {
        val start = index * STAGGER
        val local = ((introProgress - start) / (1f - STAGGER * (SeatSection.entries.size - 1))).coerceIn(0f, 1f)
        if (local <= 0f) return
        val area = VenueLayout.sectionArea(section)
        val isSelected = section == selectedSection
        val dimmed = selectedSection != null && !isSelected
        val grow = if (isSelected) 0.6f + 0.4f * sin(pulse * 2f) else 0f
        val appear = 0.7f + 0.3f * local
        val halfW = (area.maxX - area.minX) / 2f * appear + grow * 0.5f
        val halfH = (area.maxZ - area.minZ) / 2f * appear + grow * 0.5f
        mapArea(area.centerX - halfW, area.centerZ - halfH, area.centerX + halfW, area.centerZ + halfH)
        val baseColor = sectionColors.getValue(section)
        val alpha = ((if (dimmed) 110 else 235) * local).toInt()
        sectionPaint.color = ColorUtils.setAlphaComponent(baseColor, alpha)
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, sectionPaint)
        if (isSelected) {
            strokePaint.alpha = (255 * local).toInt()
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, strokePaint)
        }
        labelPaint.alpha = (255 * local).toInt()
        canvas.drawText(
            sectionLabels.getValue(section),
            rect.centerX(),
            rect.centerY() + labelPaint.textSize / 3f,
            labelPaint
        )
        labelPaint.alpha = 255
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val worldX = (event.x - offsetX) / scale
            val worldZ = (event.y - offsetY) / scale
            val hit = SeatSection.entries.firstOrNull { VenueLayout.sectionArea(it).contains(worldX, worldZ) }
            if (hit != null) {
                performClick()
                selectedSection = hit
                onSectionSelected?.invoke(hit)
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    private fun mapArea(minX: Float, minZ: Float, maxX: Float, maxZ: Float) {
        rect.set(mapX(minX), mapY(minZ), mapX(maxX), mapY(maxZ))
    }

    private fun mapX(x: Float): Float = offsetX + x * scale

    private fun mapY(z: Float): Float = offsetY + z * scale

    private companion object {
        const val INTRO_DURATION_MILLIS = 1100L
        const val PULSE_DURATION_MILLIS = 2400L
        const val STAGGER = 0.15f
    }
}
