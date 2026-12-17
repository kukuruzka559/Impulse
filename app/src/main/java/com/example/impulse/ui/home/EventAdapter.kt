package com.example.impulse.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.impulse.R
import com.example.impulse.domain.model.Event
import com.example.impulse.databinding.ItemEventBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

        Glide.with(binding.ivEventImage)
            .load(event.imageUrl)
            .placeholder(R.drawable.event_placeholder)
            .error(R.drawable.event_placeholder)
            .into(binding.ivEventImage)
        binding.tvEventTitle.text = event.title
        binding.tvEventDescription.text = event.description
        binding.tvEventDate.text = SimpleDateFormat("d MMMM", Locale("ru")).format(Date(event.startAtMillis))
        binding.tvEventTime.text = SimpleDateFormat("H:mm", Locale.getDefault()).format(Date(event.startAtMillis)) +
            event.endAtMillis.takeIf { it != event.startAtMillis }?.let { " - " + SimpleDateFormat("H:mm", Locale.getDefault()).format(Date(it)) }.orEmpty()
        binding.tvAuthorName.text = event.authorName
        binding.ivAuthorAvatar.setImageResource(R.drawable.ic_avatar_placeholder)
        binding.tvEventAddress.text = event.location
        binding.tvParticipants.text =
            "${event.participantsCount} участников"


        binding.btnEditEvent.visibility =
            if (showEditButton) View.VISIBLE else View.GONE

    }

    override fun getItemCount(): Int = events.size
}

