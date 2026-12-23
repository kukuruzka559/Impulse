package com.example.impulse.ui.home

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.R
import com.example.impulse.domain.model.Event
import com.example.impulse.databinding.ItemEventBinding
import com.example.impulse.ui.images.loadImpulseImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class EventAdapter(
    events: List<Event>,
    private var showEditButton: Boolean = false,
    private val onAuthorClick: (Long) -> Unit = {},
    private val onEdit: (Event) -> Unit = {},
    private val onAddToCalendar: (Event) -> Unit = {},
    private val onShowOnMap: (Event) -> Unit = {},
    private val onShare: (Event) -> Unit = {},
    private val calendarEventIds: Set<Long> = emptySet(),
    private val pendingCalendarIds: Set<Long> = emptySet()
) : RecyclerView.Adapter<EventAdapter.EventViewHolder>() {

    private var events: List<Event> = events.toList()

    fun submitList(items: List<Event>) {
        val updatedItems = items.toList()
        val previousItems = events
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize() = previousItems.size
            override fun getNewListSize() = updatedItems.size
            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int) =
                previousItems[oldItemPosition].id == updatedItems[newItemPosition].id
            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int) =
                previousItems[oldItemPosition] == updatedItems[newItemPosition]
        })
        events = updatedItems
        diff.dispatchUpdatesTo(this)
    }

    fun setShowEditButton(show: Boolean) {
        if (showEditButton == show) return
        showEditButton = show
        notifyItemRangeChanged(0, itemCount)
    }

    class EventViewHolder(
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
        binding.tvEventDate.text = SimpleDateFormat("d MMMM", Locale.forLanguageTag("ru")).format(Date(event.startAtMillis))
        val timeFormatter = SimpleDateFormat("H:mm", Locale.getDefault())
        val startTime = timeFormatter.format(Date(event.startAtMillis))
        val endTime = event.endAtMillis.takeIf { it != event.startAtMillis }?.let { timeFormatter.format(Date(it)) }
        binding.tvEventTime.text = if (endTime == null) startTime else
            binding.root.context.getString(R.string.event_time_range, startTime, endTime)
        binding.tvAuthorName.text = event.authorName
        binding.ivAuthorAvatar.loadImpulseImage(event.authorAvatarUrl, R.drawable.ic_avatar_placeholder, circleCrop = true)
        val openAuthor = View.OnClickListener {
            if (event.authorId > 0L) onAuthorClick(event.authorId)
        }
        binding.tvAuthorName.setOnClickListener(openAuthor)
        binding.ivAuthorAvatar.setOnClickListener(openAuthor)
        binding.tvEventAddress.text = event.location
        binding.tvParticipants.text = binding.root.context.resources.getQuantityString(
            R.plurals.event_participants_count,
            event.participantsCount,
            event.participantsCount
        )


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

