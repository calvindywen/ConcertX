package com.example.concertx.ui.booking.venue3d

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import android.view.MotionEvent

class VenueGlView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {

    private var venueRenderer: VenueRenderer? = null
    private var lastX = 0f
    private var lastY = 0f

    init {
        setEGLContextClientVersion(GLES_VERSION)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        preserveEGLContextOnPause = true
    }

    fun attach(renderer: VenueRenderer) {
        venueRenderer = renderer
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastX
                val dy = event.y - lastY
                lastX = event.x
                lastY = event.y
                val renderer = venueRenderer ?: return true
                queueEvent { renderer.look(dx, dy) }
            }
        }
        return true
    }

    private companion object {
        const val GLES_VERSION = 2
    }
}
