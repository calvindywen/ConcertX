package com.example.concertx.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.concertx.data.Concert
import com.example.concertx.databinding.ItemConcertBinding
import com.example.concertx.util.Formatters
import com.example.concertx.util.PosterLoader

class ConcertAdapter(
    private val onConcertClick: (Concert) -> Unit
) : ListAdapter<Concert, ConcertAdapter.ConcertViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ConcertViewHolder =
        ConcertViewHolder(
            ItemConcertBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )

    override fun onBindViewHolder(holder: ConcertViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ConcertViewHolder(
        private val binding: ItemConcertBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(concert: Concert) {
            PosterLoader.load(binding.imagePoster, concert.image)
            binding.textTitle.text = concert.title
            binding.textVenue.text = concert.venue
            binding.textCity.text = concert.city
            binding.textDate.text = Formatters.date(concert.date)
            binding.root.setOnClickListener { onConcertClick(concert) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<Concert>() {
        override fun areItemsTheSame(oldItem: Concert, newItem: Concert): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: Concert, newItem: Concert): Boolean =
            oldItem == newItem
    }
}
