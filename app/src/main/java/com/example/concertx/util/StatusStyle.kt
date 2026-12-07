package com.example.concertx.util

import android.content.res.ColorStateList
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.example.concertx.R
import com.example.concertx.data.booking.TicketStatus
import com.google.android.material.chip.Chip

object StatusStyle {

    private const val CHIP_BACKGROUND_ALPHA = 40

    @ColorRes
    fun colorRes(status: TicketStatus): Int = when (status) {
        TicketStatus.PAID -> R.color.status_success
        TicketStatus.CHECKED_IN -> R.color.section_cat2
        TicketStatus.WAITING_PAYMENT, TicketStatus.PAY_AT_VENUE -> R.color.status_warning
        TicketStatus.CANCELLED, TicketStatus.EXPIRED -> R.color.status_neutral
    }

    fun apply(chip: Chip, status: TicketStatus) {
        val color = ContextCompat.getColor(chip.context, colorRes(status))
        chip.setText(status.labelRes)
        chip.setTextColor(color)
        chip.chipBackgroundColor = ColorStateList.valueOf(ColorUtils.setAlphaComponent(color, CHIP_BACKGROUND_ALPHA))
        chip.chipStrokeWidth = 0f
    }
}
