package com.example.impulse.ui.home

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.R
import com.example.impulse.domain.model.Event
import com.example.impulse.databinding.ItemEventBinding
import com.example.impulse.ui.images.loadImpulseImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class EventAdapter(
    private val events: List<Event>,
    private val showEditButton: Boolean = false,
    private val onAuthorClick: (Long) -> Unit = {},
    private val onEdit: (Event) -> Unit = {},
    private val onAddToCalendar: (Event) -> Unit = {},
    private val onShowOnMap: (Event) -> Unit = {},
    private val onShare: (Event) -> Unit = {},
    private val calendarEventIds: Set<Long> = emptySet(),
    private val pendingCalendarIds: Set<Long> = emptySet()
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

        binding.ivEventImage.loadImpulseImage(event.imageUrl, R.drawable.event_placeholder)
        binding.tvEventTitle.text = event.title
        binding.tvEventDescription.text = event.description
        binding.tvEventDate.text = SimpleDateFormat("d MMMM", Locale("ru")).format(Date(event.startAtMillis))
        binding.tvEventTime.text = SimpleDateFormat("H:mm", Locale.getDefault()).format(Date(event.startAtMillis)) +
            event.endAtMillis.takeIf { it != event.startAtMillis }?.let { " - " + SimpleDateFormat("H:mm", Locale.getDefault()).format(Date(it)) }.orEmpty()
        binding.tvAuthorName.text = event.authorName
        binding.ivAuthorAvatar.loadImpulseImage(event.authorAvatarUrl, R.drawable.ic_avatar_placeholder, circleCrop = true)
        val openAuthor = View.OnClickListener {
            if (event.authorId > 0L) onAuthorClick(event.authorId)
        }
        binding.tvAuthorName.setOnClickListener(openAuthor)
        binding.ivAuthorAvatar.setOnClickListener(openAuthor)
        binding.tvEventAddress.text = event.location
        binding.tvParticipants.text =
            "${event.participantsCount} участников"


        binding.btnEditEvent.visibility =
            if (showEditButton) View.VISIBLE else View.GONE
        binding.btnEditEvent.setOnClickListener { onEdit(event) }
        val context = binding.root.context
        val inCalendar = event.id in calendarEventIds
        binding.btnAddToCalendar.isEnabled = !inCalendar && event.id !in pendingCalendarIds
        if (inCalendar) {
            binding.btnAddToCalendar.text = context.getString(R.string.event_in_calendar)
            binding.btnAddToCalendar.contentDescription = context.getString(R.string.event_in_calendar)
            binding.btnAddToCalendar.backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(context, R.color.color_secondary_button_background))
            binding.btnAddToCalendar.setTextColor(ContextCompat.getColor(context, R.color.color_dark_gray))
            binding.btnAddToCalendar.iconTint =
                ColorStateList.valueOf(ContextCompat.getColor(context, R.color.color_dark_gray))
        } else {
            binding.btnAddToCalendar.text = context.getString(R.string.event_add_to_calendar)
            binding.btnAddToCalendar.contentDescription = context.getString(R.string.event_add_to_calendar)
            binding.btnAddToCalendar.backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(context, R.color.color_accent_blue))
            binding.btnAddToCalendar.setTextColor(ContextCompat.getColor(context, R.color.color_white))
            binding.btnAddToCalendar.iconTint =
                ColorStateList.valueOf(ContextCompat.getColor(context, R.color.color_white))
        }
        binding.btnAddToCalendar.setOnClickListener { onAddToCalendar(event) }
        binding.btnEventLocation.setOnClickListener { onShowOnMap(event) }
        binding.btnShareEvent.setOnClickListener { onShare(event) }

    }

    override fun getItemCount(): Int = events.size
}

