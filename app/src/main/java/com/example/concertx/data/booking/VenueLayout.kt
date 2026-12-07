package com.example.concertx.data.booking

import kotlin.random.Random

object VenueLayout {

    const val MIN_X = -28f
    const val MAX_X = 28f
    const val MIN_Z = -10f
    const val MAX_Z = 50f
    const val SEAT_SPACING = 0.9f
    const val EYE_HEIGHT = 1.15f
    const val STANDING_EYE_HEIGHT = 1.65f

    val STAGE = Area(-12f, -8f, 12f, 0f)
    val SCREEN = Area(-10f, -8.4f, 10f, -8f)
    val FESTIVAL_AREA = Area(-14f, 12f, 14f, 26f)
    val STAGE_TARGET = floatArrayOf(0f, 3f, -4f)
    val FESTIVAL_VIEWPOINT = floatArrayOf(0f, 0f, 17f)

    data class Area(val minX: Float, val minZ: Float, val maxX: Float, val maxZ: Float) {
        val centerX: Float get() = (minX + maxX) / 2f
        val centerZ: Float get() = (minZ + maxZ) / 2f
        fun contains(x: Float, z: Float): Boolean = x in minX..maxX && z in minZ..maxZ
    }

    fun rowZ(section: SeatSection, row: Int): Float = when (section) {
        SeatSection.VIP -> 6.5f + row * 1.0f
        SeatSection.CAT1 -> 30f + row * 1.1f
        SeatSection.CAT2 -> 41f + row * 1.1f
        SeatSection.FESTIVAL -> FESTIVAL_AREA.centerZ
    }

    fun rowY(section: SeatSection, row: Int): Float = when (section) {
        SeatSection.CAT1 -> 1.0f + row * 0.55f
        SeatSection.CAT2 -> 7.5f + row * 0.6f
        else -> 0f
    }

    fun seatX(section: SeatSection, number: Int): Float =
        (number - 1 - (section.seatsPerRow - 1) / 2f) * SEAT_SPACING

    fun seatPosition(seat: Seat): FloatArray =
        floatArrayOf(seatX(seat.section, seat.number), rowY(seat.section, seat.row), rowZ(seat.section, seat.row))

    fun eyePosition(seat: Seat?): FloatArray {
        if (seat == null) {
            return floatArrayOf(FESTIVAL_VIEWPOINT[0], STANDING_EYE_HEIGHT, FESTIVAL_VIEWPOINT[2])
        }
        val base = seatPosition(seat)
        return floatArrayOf(base[0], base[1] + EYE_HEIGHT, base[2])
    }

    fun sectionArea(section: SeatSection): Area {
        if (!section.isSeated) return FESTIVAL_AREA
        val halfWidth = section.seatsPerRow * SEAT_SPACING / 2f + 0.4f
        return Area(
            -halfWidth,
            rowZ(section, 0) - 0.7f,
            halfWidth,
            rowZ(section, section.rows - 1) + 0.7f
        )
    }

    fun seededTakenSeats(concertId: Int, section: SeatSection): Set<String> {
        if (!section.isSeated) return emptySet()
        val random = Random(concertId * 131 + section.ordinal * 17)
        val ratio = 0.18f + random.nextFloat() * 0.2f
        return buildSet {
            for (row in 0 until section.rows) {
                for (number in 1..section.seatsPerRow) {
                    if (random.nextFloat() < ratio) add(Seat(section, row, number).label)
                }
            }
        }
    }
}
