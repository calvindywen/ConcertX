package com.example.concertx.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.EditText
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.concertx.R
import com.example.concertx.data.TransactionItem
import com.example.concertx.databinding.ItemTransactionBinding
import com.example.concertx.util.Formatters
import com.example.concertx.util.PosterLoader

class TransactionAdapter(
    private val onUpdate: (TransactionItem, EditText) -> Unit,
    private val onDelete: (TransactionItem) -> Unit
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
            binding.textTitle.text = item.title
            binding.textVenue.text = item.venue
            binding.textDate.text = Formatters.date(item.date)
            binding.textQuantity.text = context.getString(R.string.transaction_quantity, item.quantity)
            binding.editQuantity.text?.clear()
            binding.editQuantity.error = null
            binding.buttonUpdate.setOnClickListener { onUpdate(item, binding.editQuantity) }
            binding.buttonDelete.setOnClickListener { onDelete(item) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<TransactionItem>() {
        override fun areItemsTheSame(oldItem: TransactionItem, newItem: TransactionItem): Boolean =
            oldItem.transactionId == newItem.transactionId

        override fun areContentsTheSame(oldItem: TransactionItem, newItem: TransactionItem): Boolean =
            oldItem == newItem
    }
}
