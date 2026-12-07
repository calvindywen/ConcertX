package com.example.concertx.data.booking

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.example.concertx.R
import kotlin.math.max
import kotlin.math.roundToInt

enum class SeatSection(
    @param:StringRes val labelRes: Int,
    @param:StringRes val descriptionRes: Int,
    @param:ColorRes val colorRes: Int,
    val priceFactor: Double,
    val rows: Int,
    val seatsPerRow: Int
) {
    VIP(R.string.section_vip, R.string.section_vip_description, R.color.section_vip, 2.0, 6, 14),
    FESTIVAL(R.string.section_festival, R.string.section_festival_description, R.color.section_festival, 1.0, 0, 0),
    CAT1(R.string.section_cat1, R.string.section_cat1_description, R.color.section_cat1, 1.4, 8, 18),
    CAT2(R.string.section_cat2, R.string.section_cat2_description, R.color.section_cat2, 0.7, 6, 22);

    val isSeated: Boolean get() = rows > 0

    fun price(basePrice: Int): Int {
        val raw = basePrice * priceFactor
        val rounded = if (raw >= PRICE_STEP) (raw / PRICE_STEP).roundToInt() * PRICE_STEP else raw.roundToInt()
        return max(1, rounded)
    }

    companion object {
        private const val PRICE_STEP = 1000

        fun fromName(name: String?): SeatSection = entries.firstOrNull { it.name == name } ?: FESTIVAL
    }
}

data class Seat(val section: SeatSection, val row: Int, val number: Int) {
    val label: String get() = rowLetter(row) + number

    companion object {
        fun rowLetter(row: Int): String = ('A' + row).toString()

        fun parse(section: SeatSection, label: String): Seat? {
            if (label.length < 2) return null
            val row = label[0] - 'A'
            val number = label.substring(1).toIntOrNull() ?: return null
            if (row !in 0 until section.rows || number !in 1..section.seatsPerRow) return null
            return Seat(section, row, number)
        }
    }
}
