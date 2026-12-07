package com.example.concertx.ui.widget

import android.view.animation.OvershootInterpolator
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import com.example.concertx.databinding.ViewForgeOverlayBinding

object ForgeOverlay {

    private const val FADE_MILLIS = 220L
    private const val CARD_START_SCALE = 0.85f
    private const val CARD_MILLIS = 380L
    private const val TEXT_SWAP_MILLIS = 140L

    fun show(overlay: ViewForgeOverlayBinding, @StringRes messageRes: Int) {
        overlay.forge.reset()
        overlay.textForge.setText(messageRes)
        overlay.root.alpha = 0f
        overlay.root.isVisible = true
        overlay.root.animate().alpha(1f).setDuration(FADE_MILLIS).start()
        overlay.cardForge.scaleX = CARD_START_SCALE
        overlay.cardForge.scaleY = CARD_START_SCALE
        overlay.cardForge.animate().scaleX(1f).scaleY(1f).setDuration(CARD_MILLIS)
            .setInterpolator(OvershootInterpolator()).start()
    }

    fun message(overlay: ViewForgeOverlayBinding, @StringRes messageRes: Int) {
        overlay.textForge.animate().alpha(0f).setDuration(TEXT_SWAP_MILLIS).withEndAction {
            overlay.textForge.setText(messageRes)
            overlay.textForge.animate().alpha(1f).setDuration(TEXT_SWAP_MILLIS).start()
        }.start()
    }

    fun hide(overlay: ViewForgeOverlayBinding) {
        overlay.forge.reset()
        overlay.root.animate().alpha(0f).setDuration(FADE_MILLIS).withEndAction {
            overlay.root.isVisible = false
        }.start()
    }
}
