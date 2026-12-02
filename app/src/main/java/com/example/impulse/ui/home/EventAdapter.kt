package com.example.impulse.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse

.data.model.Event
import com.example.impulse

.databinding.ItemEventBinding

class EventAdapter(
    private val events: List<Event>,
    private val showEditButton: Boolean = false
) : RecyclerView.Adapter<EventAdapter.EventViewHolder>() {

    inner class EventViewHolder(
        val binding: ItemEventBinding
    ) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): EventViewHolder {

        val binding = ItemEventBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )

        return EventViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: EventViewHolder,
        position: Int
    ) {
        val event = events[position]
        val binding = holder.binding

        binding.ivEventImage.setImageResource(event.image)
        binding.tvEventTitle.text = event.title
        binding.tvEventDescription.text = event.description
        binding.tvEventDate.text = event.date
        binding.tvEventTime.text = event.time
        binding.tvAuthorName.text = event.authorName
        binding.ivAuthorAvatar.setImageResource(event.authorAvatar)
        binding.tvEventAddress.text = event.address
        binding.tvParticipants.text =
            "${event.participants} участников"


        binding.btnEditEvent.visibility =
            if (showEditButton) View.VISIBLE else View.GONE

    }

    override fun getItemCount(): Int = events.size
}

