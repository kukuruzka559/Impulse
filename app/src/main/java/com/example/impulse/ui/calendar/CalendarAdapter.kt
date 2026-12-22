
package com.example.impulse.ui.calendar

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.R
import com.example.impulse.domain.model.Event
import com.example.impulse.ui.images.loadImpulseImage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class CalendarAdapter(
    private val onRemoveEvent: (Event) -> Unit = {}
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_YEAR = 0
        private const val TYPE_MONTH = 1
        private const val TYPE_DAY = 2
    }

    private val items = mutableListOf<CalendarListItem>()

    private val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun submitList(newItems: List<CalendarListItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun getItem(position: Int): CalendarListItem? {
        return items.getOrNull(position)
    }

    override fun getItemViewType(position: Int): Int {
        return when (items[position]) {
            is CalendarListItem.Year -> TYPE_YEAR
            is CalendarListItem.Month -> TYPE_MONTH
            is CalendarListItem.Day -> TYPE_DAY
        }
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): RecyclerView.ViewHolder {

        val inflater = LayoutInflater.from(parent.context)

        return when (viewType) {

            TYPE_YEAR -> {
                val view = inflater.inflate(
                    R.layout.item_calendar_year,
                    parent,
                    false
                )
                YearViewHolder(view)
            }

            TYPE_MONTH -> {
                val view = inflater.inflate(
                    R.layout.item_calendar_month,
                    parent,
                    false
                )
                MonthViewHolder(view)
            }

            else -> {
                val view = inflater.inflate(
                    R.layout.item_calendar_day,
                    parent,
                    false
                )
                DayViewHolder(view)
            }
        }
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(
        holder: RecyclerView.ViewHolder,
        position: Int
    ) {

        when (val item = items[position]) {

            is CalendarListItem.Year -> {
                (holder as YearViewHolder).bind(item)
            }

            is CalendarListItem.Month -> {
                (holder as MonthViewHolder).bind(item)
//                onMonthVisible(item.year, item.month)
            }

            is CalendarListItem.Day -> {
                (holder as DayViewHolder).bind(item)
            }
        }
    }

    class YearViewHolder(view: View) :
        RecyclerView.ViewHolder(view) {

        private val tvYear: TextView =
            view.findViewById(R.id.tvYear)

        fun bind(item: CalendarListItem.Year) {
            tvYear.text = item.year.toString()
        }
    }

    class MonthViewHolder(view: View) :
        RecyclerView.ViewHolder(view) {

        private val tvMonth: TextView =
            view.findViewById(R.id.tvMonth)

        fun bind(item: CalendarListItem.Month) {

            val calendar = Calendar.getInstance().apply {
                set(Calendar.YEAR, item.year)
                set(Calendar.MONTH, item.month)
            }

            val formatter = SimpleDateFormat(
                "LLLL",
                Locale("ru")
            )

            tvMonth.text = formatter.format(calendar.time)
                .replaceFirstChar { it.uppercase() }
        }
    }

    inner class DayViewHolder(view: View) :
        RecyclerView.ViewHolder(view) {

        private val tvDayOfWeek: TextView =
            view.findViewById(R.id.tvDayOfWeek)

        private val tvDayNumber: TextView =
            view.findViewById(R.id.tvDayNumber)

        private val eventsContainer: LinearLayout =
            view.findViewById(R.id.eventsContainer)

        fun bind(item: CalendarListItem.Day) {

            val calendar = Calendar.getInstance().apply {
                timeInMillis = item.dateMillis
            }

            val weekFormatter = SimpleDateFormat(
                "EE",
                Locale("ru")
            )

            tvDayOfWeek.text = weekFormatter
                .format(calendar.time)
                .uppercase(Locale("ru"))

            tvDayNumber.text =
                calendar.get(Calendar.DAY_OF_MONTH).toString()

            val isToday = item.dateMillis == today

            if (isToday) {
                tvDayNumber.setBackgroundResource(
                    R.drawable.bg_calendar_today
                )
                tvDayNumber.setTextColor(Color.WHITE)
            } else {
                tvDayNumber.background = null
                tvDayNumber.setTextColor(
                    itemView.context.getColor(
                        R.color.color_dark_gray
                    )
                )
            }

            eventsContainer.removeAllViews()

            item.events.forEach { event ->

                val eventView = LayoutInflater.from(
                    itemView.context
                ).inflate(
                    R.layout.item_calendar_agenda_event,
                    eventsContainer,
                    false
                )

                bindEvent(eventView, event)

                eventsContainer.addView(eventView)
            }
        }

        private fun bindEvent(
            view: View,
            event: Event
        ) {

            view.findViewById<ImageView>(
                R.id.ivEventImage
            ).loadImpulseImage(
                event.imageUrl,
                R.drawable.event_placeholder
            )

            view.findViewById<TextView>(
                R.id.tvEventTitle
            ).text = event.title

            view.findViewById<TextView>(
                R.id.tvEventDescription
            ).text = event.description.ifBlank {
                "Описание отсутствует"
            }

            view.findViewById<ImageView>(
                R.id.ivAuthorAvatar
            ).loadImpulseImage(
                event.authorAvatarUrl,
                R.drawable.ic_avatar_placeholder,
                circleCrop = true
            )

            view.findViewById<TextView>(
                R.id.tvAuthorName
            ).text = event.authorName

            view.findViewById<View>(
                R.id.btnRemoveEvent
            ).setOnClickListener { onRemoveEvent(event) }

            view.findViewById<TextView>(
                R.id.tvEventTime
            ).text = formatTime(event.startAtMillis) +
                    " - " + formatTime(event.endAtMillis)

            view.findViewById<TextView>(
                R.id.tvEventParticipants
            ).text = event.participantsCount.toString()

            view.findViewById<TextView>(
                R.id.tvEventLocation
            ).text = event.location
        }

        private fun formatTime(millis: Long): String {
            return SimpleDateFormat(
                "H:mm",
                Locale.getDefault()
            ).format(Date(millis))
        }
    }
}
