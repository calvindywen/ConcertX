package com.example.concertx.data.booking

import java.security.SecureRandom

data class BookingRequest(
    val userId: Long,
    val concertId: Int,
    val section: SeatSection,
    val seats: List<String>,
    val quantity: Int,
    val paymentMethod: PaymentMethod,
    val totalPrice: Long,
    val ticketCode: String,
    val createdAt: Long,
    val paymentDeadline: Long
)

object TicketCodes {

    private const val PREFIX = "CX-"
    private const val QR_SCHEME = "CONCERTX:"
    private const val CODE_LENGTH = 8
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    fun newCode(): String = PREFIX + (1..CODE_LENGTH)
        .map { ALPHABET[random.nextInt(ALPHABET.length)] }
        .joinToString("")

    fun qrPayload(ticketCode: String): String = QR_SCHEME + ticketCode

    fun parse(raw: String): String? {
        val cleaned = raw.trim().uppercase()
        val code = when {
            cleaned.startsWith(QR_SCHEME) -> cleaned.removePrefix(QR_SCHEME)
            cleaned.startsWith(PREFIX) -> cleaned
            cleaned.length == CODE_LENGTH -> PREFIX + cleaned
            else -> return null
        }
        return code.takeIf { it.length == PREFIX.length + CODE_LENGTH }
    }
}

object Pricing {
    const val SERVICE_FEE_PER_TICKET = 5000L
    const val MAX_TICKETS_PER_BOOKING = 6
    const val PAYMENT_WINDOW_MILLIS = 15 * 60 * 1000L

    fun ticketsSubtotal(section: SeatSection, basePrice: Int, quantity: Int): Long =
        section.price(basePrice).toLong() * quantity

    fun serviceFee(quantity: Int): Long = SERVICE_FEE_PER_TICKET * quantity

    fun total(section: SeatSection, basePrice: Int, quantity: Int): Long =
        ticketsSubtotal(section, basePrice, quantity) + serviceFee(quantity)
}
