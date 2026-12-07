package com.example.concertx.data.booking

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.concertx.R

enum class PaymentMethod(
    @param:StringRes val labelRes: Int,
    @param:StringRes val descriptionRes: Int,
    @param:DrawableRes val iconRes: Int,
    val needsOnlinePayment: Boolean
) {
    QRIS(R.string.payment_qris, R.string.payment_qris_description, R.drawable.ic_qr, true),
    VIRTUAL_ACCOUNT(R.string.payment_va, R.string.payment_va_description, R.drawable.ic_bank, true),
    E_WALLET(R.string.payment_ewallet, R.string.payment_ewallet_description, R.drawable.ic_wallet, true),
    PAY_AT_VENUE(R.string.payment_venue, R.string.payment_venue_description, R.drawable.ic_store, false);

    companion object {
        fun fromName(name: String?): PaymentMethod = entries.firstOrNull { it.name == name } ?: QRIS
    }
}

enum class TicketStatus(@param:StringRes val labelRes: Int, val isActive: Boolean, val canEnter: Boolean) {
    WAITING_PAYMENT(R.string.status_waiting_payment, true, false),
    PAY_AT_VENUE(R.string.status_pay_at_venue, true, true),
    PAID(R.string.status_paid, true, true),
    CHECKED_IN(R.string.status_checked_in, false, false),
    CANCELLED(R.string.status_cancelled, false, false),
    EXPIRED(R.string.status_expired, false, false);

    companion object {
        fun fromName(name: String?): TicketStatus = entries.firstOrNull { it.name == name } ?: PAID
    }
}
