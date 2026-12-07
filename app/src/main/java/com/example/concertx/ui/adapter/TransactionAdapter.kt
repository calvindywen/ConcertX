package com.example.concertx.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.concertx.R
import com.example.concertx.data.TransactionItem
import com.example.concertx.data.booking.TicketStatus
import com.example.concertx.databinding.ItemTransactionBinding
import com.example.concertx.util.Formatters
import com.example.concertx.util.PosterLoader
import com.example.concertx.util.StatusStyle

class TransactionAdapter(
    private val onOpen: (TransactionItem) -> Unit
) : ListAdapter<TransactionItem, TransactionAdapter.TransactionViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder =
        TransactionViewHolder(
            ItemTransactionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class TransactionViewHolder(
        private val binding: ItemTransactionBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: TransactionItem) {
            val context = binding.root.context
            PosterLoader.load(binding.imagePoster, item.image)
            StatusStyle.apply(binding.chipStatus, item.status)
            binding.textTitle.text = item.title
            binding.textDate.text = context.getString(R.string.booking_venue_line, item.venue, Formatters.date(item.date))
            val sectionName = context.getString(item.section.labelRes)
            binding.textSeats.text = if (item.seats.isEmpty()) {
                context.resources.getQuantityString(R.plurals.booking_summary_standing, item.quantity, item.quantity, sectionName)
            } else {
                context.resources.getQuantityString(
                    R.plurals.booking_summary_seats,
                    item.quantity,
                    item.quantity,
                    sectionName,
                    item.seats.joinToString(", ")
                )
            }
            binding.textExtra.text = if (item.status == TicketStatus.WAITING_PAYMENT) {
                context.getString(R.string.ticket_pay_before, Formatters.dateTime(item.paymentDeadline))
            } else {
                context.getString(R.string.ticket_code_line, item.ticketCode, Formatters.rupiah(context, item.totalPrice))
            }
            binding.root.alpha = if (item.status.isActive) 1f else INACTIVE_ALPHA
            binding.root.setOnClickListener { onOpen(item) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<TransactionItem>() {
        override fun areItemsTheSame(oldItem: TransactionItem, newItem: TransactionItem): Boolean =
            oldItem.transactionId == newItem.transactionId

        override fun areContentsTheSame(oldItem: TransactionItem, newItem: TransactionItem): Boolean =
            oldItem == newItem
    }

    private companion object {
        const val INACTIVE_ALPHA = 0.7f
    }
}
