package com.example.concertx.data

import com.example.concertx.data.booking.PaymentMethod
import com.example.concertx.data.booking.SeatSection
import com.example.concertx.data.booking.TicketStatus

data class TransactionItem(
    val transactionId: Long,
    val concertId: Int,
    val userId: Long,
    val title: String,
    val artist: String,
    val venue: String,
    val city: String,
    val date: String,
    val image: String,
    val quantity: Int,
    val section: SeatSection,
    val seats: List<String>,
    val paymentMethod: PaymentMethod,
    val status: TicketStatus,
    val ticketCode: String,
    val totalPrice: Long,
    val createdAt: Long,
    val paymentDeadline: Long,
    val paidAt: Long,
    val checkedInAt: Long
)
