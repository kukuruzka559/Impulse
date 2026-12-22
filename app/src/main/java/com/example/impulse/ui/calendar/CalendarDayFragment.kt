package com.example.impulse.ui.calendar

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.impulse.R
import com.example.impulse.domain.model.Event
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.images.loadImpulseImage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlinx.coroutines.launch

class CalendarDayFragment : Fragment(R.layout.fragment_calendar_day) {

    private lateinit var tvDayTitle: TextView
    private lateinit var dayMonthGrid: MonthGridView
    private lateinit var tvDayEmpty: TextView
    private lateinit var timelineContainer: FrameLayout
    private lateinit var scrollView: ScrollView

    private var selectedDayStart: Long = 0L
    private var currentEvents: List<Event> = emptyList()
    private var dataArrived = false
    private val viewModel: CalendarViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tvDayTitle = view.findViewById(R.id.tvDayTitle)
        dayMonthGrid = view.findViewById(R.id.dayMonthGrid)
        tvDayEmpty = view.findViewById(R.id.tvDayEmpty)
        timelineContainer = view.findViewById(R.id.dayTimelineContainer)
        scrollView = view.findViewById(R.id.dayScroll)

        val savedDay = savedInstanceState?.getLong(KEY_SELECTED_DAY) ?: 0L
        val argDay = arguments?.getLong(ARG_DATE_MILLIS) ?: 0L
        val initialDay = when {
            savedDay > 0L -> savedDay
            argDay > 0L -> argDay
            else -> System.currentTimeMillis()
        }
        selectedDayStart = startOfDay(initialDay)

        view.findViewById<ImageView>(R.id.ivDayBack).setOnClickListener {
            findNavController().navigateUp()
        }
        dayMonthGrid.onDayClick = { dayStart -> selectDay(dayStart) }
        view.findViewById<View>(R.id.btnAddDayEvent).setOnClickListener {
            findNavController().navigate(R.id.action_calendarDayFragment_to_createEventFragment)
        }

        render()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { state ->
                    when (state) {
                        is ScreenState.Success -> currentEvents = state.data
                        is ScreenState.Error -> {
                            currentEvents = state.cachedData.orEmpty()
                            Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        }
                        ScreenState.Empty -> currentEvents = emptyList()
                        ScreenState.Loading -> Unit
                    }
                    if (state !is ScreenState.Loading) dataArrived = true
                    render()
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (selectedDayStart > 0L) outState.putLong(KEY_SELECTED_DAY, selectedDayStart)
    }

    override fun onResume() {
        super.onResume()
        if (::tvDayTitle.isInitialized) viewModel.refresh()
    }

    private fun selectDay(dayMillis: Long) {
        selectedDayStart = startOfDay(dayMillis)
        scrollView.scrollTo(0, 0)
        render()
    }

    private fun render() {
        tvDayTitle.text = formatMonthDayYear(selectedDayStart)
        val calendar = Calendar.getInstance().apply { timeInMillis = selectedDayStart }
        dayMonthGrid.setMonth(
            year = calendar.get(Calendar.YEAR),
            month = calendar.get(Calendar.MONTH),
            selectedDayMillis = selectedDayStart,
            events = currentEvents
        )
        renderTimeline()
    }

    private fun renderTimeline() {
        val dayEvents = eventsOnDay(currentEvents, selectedDayStart)
        if (dayEvents.isEmpty()) {
            timelineContainer.removeAllViews()
            timelineContainer.visibility = View.GONE
            tvDayEmpty.visibility = if (dataArrived) View.VISIBLE else View.GONE
            return
        }
        tvDayEmpty.visibility = View.GONE
        timelineContainer.visibility = View.VISIBLE

        if (timelineContainer.width == 0) {
            timelineContainer.post { if (view != null) renderTimeline() }
            return
        }
        timelineContainer.removeAllViews()

        val density = resources.displayMetrics.density
        val hourHeight = dpToPx(HOUR_HEIGHT_DP, density)
        val leftWidth = dpToPx(TIME_COLUMN_WIDTH_DP, density)
        val rightMargin = dpToPx(16, density)
        val topOffset = dpToPx(8, density)
        val columnGap = dpToPx(6, density)
        val minCardHeight = dpToPx(MIN_CARD_HEIGHT_DP, density)

        val slots = dayEvents.map { event ->
            val startMinutes = minutesFromDayStart(event.startAtMillis).coerceIn(0, MINUTES_PER_DAY)
            val endMinutes = max(
                minutesFromDayStart(maxOf(event.endAtMillis, event.startAtMillis)),
                startMinutes + 1
            ).coerceAtMost(MINUTES_PER_DAY)
            Slot(event, startMinutes, endMinutes)
        }

        val earliestStart = slots.minOf { it.startMinutes }
        val latestEnd = slots.maxOf { it.endMinutes }
        val startHour = (earliestStart / 60).coerceIn(0, 23)
        val endHour = (max((latestEnd + 59) / 60, startHour + 5)).coerceAtMost(24)

        val labelColor = ContextCompat.getColor(requireContext(), R.color.color_dark_gray)
        val lineColor = ContextCompat.getColor(requireContext(), R.color.color_border_gray)

        for (hour in startHour..endHour) {
            val offsetY = topOffset + (hour - startHour) * hourHeight
            val label = TextView(requireContext()).apply {
                text = String.format(Locale.getDefault(), "%d:00", hour)
                setTextColor(labelColor)
                textSize = 13f
                gravity = Gravity.TOP or Gravity.END
                includeFontPadding = false
                setPadding(0, 0, dpToPx(8, density), 0)
            }
            timelineContainer.addView(
                label,
                FrameLayout.LayoutParams(leftWidth, hourHeight).apply {
                    leftMargin = 0
                    topMargin = offsetY
                }
            )

            val line = View(requireContext()).apply {
                setBackgroundColor(lineColor)
            }
            timelineContainer.addView(
                line,
                FrameLayout.LayoutParams(
                    max(0, timelineContainer.width - leftWidth - rightMargin),
                    max(1, dpToPx(1, density))
                ).apply {
                    leftMargin = leftWidth
                    topMargin = offsetY
                }
            )
        }

        val laneEnds = mutableListOf<Int>()
        slots.forEach { slot ->
            val occupiedEnd = max(slot.endMinutes, slot.startMinutes + MIN_CARD_MINUTES)
            var lane = laneEnds.indexOfFirst { it <= slot.startMinutes }
            if (lane == -1) {
                lane = laneEnds.size
                laneEnds.add(occupiedEnd)
            } else {
                laneEnds[lane] = occupiedEnd
            }
            slot.lane = lane
        }
        val laneCount = laneEnds.size.coerceAtLeast(1)
        val areaWidth = max(0, timelineContainer.width - leftWidth - rightMargin)
        val laneWidth = if (laneCount == 1) {
            areaWidth
        } else {
            (areaWidth - columnGap * (laneCount - 1)) / laneCount
        }

        var maxBottom = topOffset + (endHour - startHour) * hourHeight
        val inflater = LayoutInflater.from(requireContext())
        slots.forEach { slot ->
            val card = inflater.inflate(R.layout.item_calendar_day_event, timelineContainer, false)
            bindEventCard(card, slot.event, narrow = laneWidth < dpToPx(190, density))
            val top = topOffset + ((slot.startMinutes - startHour * 60) * hourHeight / 60f).toInt()
            val bottom = topOffset + ((slot.endMinutes - startHour * 60) * hourHeight / 60f).toInt()
            val height = max(bottom - top - dpToPx(4, density), minCardHeight)
            card.layoutParams = FrameLayout.LayoutParams(laneWidth, height).apply {
                leftMargin = leftWidth + slot.lane * (laneWidth + columnGap)
                topMargin = top
            }
            timelineContainer.addView(card)
            maxBottom = max(maxBottom, top + height)
        }

        val params = timelineContainer.layoutParams
        params.height = maxBottom + dpToPx(16, density)
        timelineContainer.layoutParams = params
    }

    private fun bindEventCard(card: View, event: Event, narrow: Boolean) {
        card.findViewById<TextView>(R.id.tvDayEventTitle).text = event.title
        card.findViewById<TextView>(R.id.tvDayEventTime).text =
            "${formatTime(event.startAtMillis)} - ${formatTime(event.endAtMillis)}"
        card.findViewById<TextView>(R.id.tvDayEventParticipants).text =
            event.participantsCount.toString()
        card.findViewById<TextView>(R.id.tvDayEventLocation).text =
            event.location.ifBlank { getString(R.string.event_location_missing) }

        val imageCard = card.findViewById<View>(R.id.dayEventImageCard)
        if (narrow) {
            imageCard.visibility = View.GONE
        } else {
            imageCard.visibility = View.VISIBLE
            card.findViewById<ImageView>(R.id.ivDayEventImage).loadImpulseImage(
                event.imageUrl,
                R.drawable.event_placeholder
            )
        }
    }

    private fun minutesFromDayStart(millis: Long): Int =
        ((millis - selectedDayStart) / 60_000L).toInt()

    private fun formatTime(millis: Long): String =
        SimpleDateFormat("H:mm", Locale.getDefault()).format(Date(millis))

    private fun dpToPx(dp: Int, density: Float): Int = (dp * density).toInt()

    private data class Slot(
        val event: Event,
        val startMinutes: Int,
        val endMinutes: Int,
        var lane: Int = 0
    )

    companion object {
        const val ARG_DATE_MILLIS = "dateMillis"
        private const val KEY_SELECTED_DAY = "calendar_day_selected"
        private const val MINUTES_PER_DAY = 24 * 60
        private const val HOUR_HEIGHT_DP = 100
        private const val TIME_COLUMN_WIDTH_DP = 56
        private const val MIN_CARD_HEIGHT_DP = 96
        private const val MIN_CARD_MINUTES = 58
    }
}
