package com.example.concertx.util

object PhoneNumber {

    enum class Format { LOCAL, INTERNATIONAL }

    data class Parsed(val format: Format, val normalized: String)

    private const val COUNTRY_PREFIX = "+62"
    private const val LOCAL_PREFIX = "0"
    private val SEPARATORS = Regex("[\\s\\-().]")
    private val SUBSCRIBER_PATTERN = Regex("^8\\d{8,11}$")

    fun parse(input: String): Parsed? {
        val cleaned = input.replace(SEPARATORS, "")
        val (format, subscriber) = when {
            cleaned.startsWith(COUNTRY_PREFIX) ->
                Format.INTERNATIONAL to cleaned.removePrefix(COUNTRY_PREFIX)
            cleaned.startsWith(LOCAL_PREFIX) ->
                Format.LOCAL to cleaned.removePrefix(LOCAL_PREFIX)
            else -> return null
        }
        if (!SUBSCRIBER_PATTERN.matches(subscriber)) return null
        return Parsed(format, COUNTRY_PREFIX + subscriber)
    }
}
