package com.example.concertx.util

import android.content.Context
import com.example.concertx.R
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

object Formatters {

    private val rupiahNumberFormat = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
    private val displayDateFormat = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)
    private val displayDateTimeFormat = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)

    fun rupiah(context: Context, amount: Int): String = rupiah(context, amount.toLong())

    fun rupiah(context: Context, amount: Long): String =
        context.getString(R.string.price_rupiah, rupiahNumberFormat.format(amount))

    fun dateTime(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(displayDateTimeFormat)

    fun countdown(millis: Long): String {
        val totalSeconds = max(0L, millis / MILLIS_PER_SECOND)
        return String.format(Locale.US, COUNTDOWN_PATTERN, totalSeconds / SECONDS_PER_MINUTE_LONG, totalSeconds % SECONDS_PER_MINUTE_LONG)
    }

    fun date(rawDate: String): String = try {
        LocalDate.parse(rawDate).format(displayDateFormat)
    } catch (_: DateTimeParseException) {
        rawDate
    }

    fun distance(context: Context, meters: Double): String =
        if (meters >= METERS_PER_KILOMETER) {
            context.getString(R.string.distance_km, meters / METERS_PER_KILOMETER)
        } else {
            context.getString(R.string.distance_m, meters.roundToInt())
        }

    fun duration(context: Context, seconds: Double): String {
        val totalMinutes = max(1, ceil(seconds / SECONDS_PER_MINUTE).toInt())
        val hours = totalMinutes / MINUTES_PER_HOUR
        val minutes = totalMinutes % MINUTES_PER_HOUR
        return if (hours > 0) {
            context.getString(R.string.duration_hours_minutes, hours, minutes)
        } else {
            context.getString(R.string.duration_minutes, totalMinutes)
        }
    }

    private const val METERS_PER_KILOMETER = 1000.0
    private const val SECONDS_PER_MINUTE = 60.0
    private const val MINUTES_PER_HOUR = 60
    private const val MILLIS_PER_SECOND = 1000L
    private const val SECONDS_PER_MINUTE_LONG = 60L
    private const val COUNTDOWN_PATTERN = "%02d:%02d"
}
