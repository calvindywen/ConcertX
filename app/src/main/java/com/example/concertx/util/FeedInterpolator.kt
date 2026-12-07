package com.example.concertx.util

import android.animation.TimeInterpolator
import kotlin.math.floor

class FeedInterpolator(private val steps: Int) : TimeInterpolator {

    override fun getInterpolation(input: Float): Float {
        val scaled = input * steps
        val step = floor(scaled)
        val within = ((scaled - step) / MOVE_PORTION).coerceAtMost(1f)
        val eased = within * within * (3f - 2f * within)
        return ((step + eased) / steps).coerceAtMost(1f)
    }

    fun stepOf(input: Float): Int = floor(input * steps).toInt()

    private companion object {
        const val MOVE_PORTION = 0.55f
    }
}
