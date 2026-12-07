package com.example.concertx.util

import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import androidx.core.view.isVisible
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.example.concertx.R

object Motion {

    private const val SLIDE_DP = 28f
    private const val STAGGER_MILLIS = 55L
    private const val DURATION_MILLIS = 420L
    private const val EXIT_MILLIS = 260L
    private const val EXIT_SLIDE_DP = -24f

    fun staggerIn(group: ViewGroup, startDelay: Long = 0L, fromTop: Boolean = false) {
        val density = group.resources.displayMetrics.density
        val offset = SLIDE_DP * density * if (fromTop) -1f else 1f
        var index = 0
        for (position in 0 until group.childCount) {
            val child = group.getChildAt(position)
            if (!child.isVisible) continue
            child.alpha = 0f
            child.translationY = offset
            child.animate().alpha(1f).translationY(0f)
                .setStartDelay(startDelay + index * STAGGER_MILLIS)
                .setDuration(DURATION_MILLIS)
                .setInterpolator(FastOutSlowInInterpolator())
                .start()
            index++
        }
    }

    fun exitUp(view: View, onEnd: () -> Unit) {
        view.animate().alpha(0f).translationY(EXIT_SLIDE_DP * view.resources.displayMetrics.density)
            .setStartDelay(0)
            .setDuration(EXIT_MILLIS)
            .setInterpolator(FastOutSlowInInterpolator())
            .withEndAction(onEnd)
            .start()
    }

    fun shake(view: View) {
        view.startAnimation(AnimationUtils.loadAnimation(view.context, R.anim.shake))
    }
}
