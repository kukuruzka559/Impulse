package com.example.impulse.ui.home


import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse

.data.model.UpcomingEvent
import com.example.impulse

.databinding.ItemUpcomingEventBinding

class UpcomingEventAdapter(
    private val events: List<UpcomingEvent>
) : RecyclerView.Adapter<UpcomingEventAdapter.UpcomingViewHolder>() {

    inner class UpcomingViewHolder(
        val binding: ItemUpcomingEventBinding
    ) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): UpcomingViewHolder {

        val binding = ItemUpcomingEventBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )

        return UpcomingViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: UpcomingViewHolder,
        position: Int
    ) {
        val event = events[position]
        val binding = holder.binding

        binding.tvUpcomingDate.text = event.date
        binding.tvUpcomingTitle.text = event.title
        binding.tvUpcomingTime.text = event.time

        // Не повторяем дату, если она совпадает с предыдущей
        val showDate = position == 0 ||
                events[position - 1].date != event.date

        binding.tvUpcomingDate.visibility =
            if (showDate) android.view.View.VISIBLE
            else android.view.View.GONE
    }

    override fun getItemCount(): Int = events.size
}
