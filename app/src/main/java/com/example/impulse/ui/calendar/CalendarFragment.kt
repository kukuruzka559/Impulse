package com.example.impulse.ui.calendar

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.R
import com.example.impulse.domain.model.Event
import com.example.impulse.ui.ScreenState
import com.google.android.material.datepicker.MaterialDatePicker
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.launch

class CalendarFragment : Fragment(R.layout.fragment_calendar) {

    private lateinit var rvCalendar: RecyclerView
    private lateinit var tvSelectedMonth: TextView
    private lateinit var ivExpandMonth: ImageView
    private lateinit var monthGrid: MonthGridView
    private lateinit var tvCalendarEmpty: TextView
    private lateinit var calendarAdapter: CalendarAdapter

    private lateinit var selectedDate: Calendar
    private var displayedMonthStart: Long = 0L
    private var gridExpanded = false
    private var currentEvents: List<Event> = emptyList()
    private var dataArrived = false
    private val viewModel: CalendarViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        rvCalendar = view.findViewById(R.id.rvCalendar)
        tvSelectedMonth = view.findViewById(R.id.tvSelectedMonth)
        ivExpandMonth = view.findViewById(R.id.ivExpandMonth)
        monthGrid = view.findViewById(R.id.monthGrid)
        tvCalendarEmpty = view.findViewById(R.id.tvCalendarEmpty)

        val savedSelected = savedInstanceState?.getLong(KEY_SELECTED_DATE) ?: 0L
        selectedDate = Calendar.getInstance().apply {
            timeInMillis = startOfDay(if (savedSelected > 0L) savedSelected else System.currentTimeMillis())
        }
        displayedMonthStart = savedInstanceState?.getLong(KEY_DISPLAYED_MONTH)?.takeIf { it > 0L }
            ?: startOfMonth(selectedDate.timeInMillis)
        gridExpanded = savedInstanceState?.getBoolean(KEY_GRID_EXPANDED) ?: false

        setupRecyclerView()
        setupHeader()
        setupMonthGrid()
        setupAddButton()
        setupScrollListener()
        applyGridState(animate = false)
        refreshCalendar()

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
                    val shouldScroll = !dataArrived && state !is ScreenState.Loading
                    if (state !is ScreenState.Loading) dataArrived = true
                    refreshCalendar(scrollToSelectedDate = shouldScroll)
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::selectedDate.isInitialized) {
            outState.putLong(KEY_SELECTED_DATE, selectedDate.timeInMillis)
            outState.putLong(KEY_DISPLAYED_MONTH, displayedMonthStart)
            outState.putBoolean(KEY_GRID_EXPANDED, gridExpanded)
        }
    }

    private fun setupRecyclerView() {
        calendarAdapter = CalendarAdapter()
        rvCalendar.layoutManager = LinearLayoutManager(requireContext())
        rvCalendar.adapter = calendarAdapter
    }

    private fun setupHeader() {
        tvSelectedMonth.setOnClickListener { showDatePicker() }
        ivExpandMonth.setOnClickListener { toggleGrid() }
    }

    private fun setupMonthGrid() {
        monthGrid.onDayClick = { dayStart -> openDay(dayStart) }
    }

    private fun setupAddButton() {
        requireView().findViewById<View>(R.id.btnAddEvent).setOnClickListener {
            findNavController().navigate(R.id.action_calendarHomeFragment_to_createEventFragment)
        }
    }

    private fun setupScrollListener() {
        rvCalendar.addOnScrollListener(
            object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    super.onScrolled(recyclerView, dx, dy)
                    if (gridExpanded) return
                    val position = (recyclerView.layoutManager as? LinearLayoutManager)
                        ?.findFirstVisibleItemPosition() ?: RecyclerView.NO_POSITION
                    if (position != RecyclerView.NO_POSITION) {
                        updateHeaderFromPosition(position)
                    }
                }
            }
        )
    }

    private fun toggleGrid() {
        gridExpanded = !gridExpanded
        if (gridExpanded && !isSameMonth(selectedDate.timeInMillis, displayedMonthStart)) {
            selectedDate = Calendar.getInstance().apply { timeInMillis = displayedMonthStart }
        }
        updateMonthGrid()
        applyGridState(animate = true)
        updateHeaderText()
        if (!gridExpanded) {
            rvCalendar.post { updateHeaderFromVisible() }
        }
    }

    private fun applyGridState(animate: Boolean) {
        monthGrid.visibility = if (gridExpanded) View.VISIBLE else View.GONE
        ivExpandMonth.contentDescription = getString(
            if (gridExpanded) R.string.calendar_collapse else R.string.calendar_expand
        )
        val rotation = if (gridExpanded) 180f else 0f
        if (animate) {
            ivExpandMonth.animate().rotation(rotation).setDuration(200).start()
        } else {
            ivExpandMonth.rotation = rotation
        }
    }

    private fun openDay(dayMillis: Long) {
        val dayStart = startOfDay(dayMillis)
        selectedDate = Calendar.getInstance().apply { timeInMillis = dayStart }
        displayedMonthStart = startOfMonth(dayStart)
        updateMonthGrid()
        updateHeaderText()
        findNavController().navigate(
            R.id.action_calendarHomeFragment_to_calendarDayFragment,
            Bundle().apply { putLong(CalendarDayFragment.ARG_DATE_MILLIS, dayStart) }
        )
    }

    private fun showDatePicker() {
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Выберите дату")
            .setSelection(toUtcDate(selectedDate))
            .build()

        picker.addOnPositiveButtonClickListener { selection ->
            val utcCalendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = selection
            }
            selectedDate = Calendar.getInstance().apply {
                set(
                    utcCalendar.get(Calendar.YEAR),
                    utcCalendar.get(Calendar.MONTH),
                    utcCalendar.get(Calendar.DAY_OF_MONTH),
                    0, 0, 0
                )
                set(Calendar.MILLISECOND, 0)
            }
            displayedMonthStart = startOfMonth(selectedDate.timeInMillis)
            refreshCalendar(scrollToSelectedDate = true)
        }

        picker.show(parentFragmentManager, "CALENDAR_DATE_PICKER")
    }

    private fun toUtcDate(calendar: Calendar): Long {
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            )
        }.timeInMillis
    }

    private fun updateMonthGrid() {
        val calendar = Calendar.getInstance().apply { timeInMillis = displayedMonthStart }
        val selectedStart = startOfDay(selectedDate.timeInMillis)
        val selectedInMonth = isSameMonth(selectedStart, displayedMonthStart)
        monthGrid.setMonth(
            year = calendar.get(Calendar.YEAR),
            month = calendar.get(Calendar.MONTH),
            selectedDayMillis = if (selectedInMonth) selectedStart else null,
            events = currentEvents
        )
    }

    private fun updateHeaderText() {
        tvSelectedMonth.text = if (gridExpanded) {
            val headerDate = if (isSameMonth(selectedDate.timeInMillis, displayedMonthStart)) {
                selectedDate.timeInMillis
            } else {
                displayedMonthStart
            }
            formatMonthDayYear(headerDate)
        } else {
            formatMonthYear(displayedMonthStart)
        }
    }

    private fun updateHeaderFromVisible() {
        val position = (rvCalendar.layoutManager as? LinearLayoutManager)
            ?.findFirstVisibleItemPosition() ?: RecyclerView.NO_POSITION
        if (position != RecyclerView.NO_POSITION) updateHeaderFromPosition(position)
    }

    private fun updateHeaderFromPosition(position: Int) {
        var index = position
        while (index < calendarAdapter.itemCount) {
            when (val item = calendarAdapter.getItem(index)) {
                is CalendarListItem.Day -> {
                    displayedMonthStart = startOfMonth(item.dateMillis)
                    updateHeaderText()
                    return
                }
                is CalendarListItem.Month -> {
                    val monthMillis = Calendar.getInstance().apply {
                        clear()
                        set(item.year, item.month, 1)
                    }.timeInMillis
                    displayedMonthStart = startOfMonth(monthMillis)
                    updateHeaderText()
                    return
                }
                is CalendarListItem.Year -> index++
                null -> return
            }
        }
    }

    private fun refreshCalendar(scrollToSelectedDate: Boolean = false) {
        val items = buildCalendarItems(currentEvents)
        calendarAdapter.submitList(items)
        updateMonthGrid()
        updateHeaderText()
        val hasDays = items.any { it is CalendarListItem.Day }
        tvCalendarEmpty.visibility = if (dataArrived && !hasDays) View.VISIBLE else View.GONE
        if (scrollToSelectedDate) scrollToDate()
    }

    private fun buildCalendarItems(events: List<Event>): List<CalendarListItem> {
        val result = mutableListOf<CalendarListItem>()
        val startCalendar = Calendar.getInstance().apply {
            timeInMillis = startOfMonth(displayedMonthStart)
        }
        var previousYear = -1
        var hasMonth = false

        for (monthOffset in 0 until 12) {
            val monthCalendar = startCalendar.clone() as Calendar
            monthCalendar.add(Calendar.MONTH, monthOffset)
            val year = monthCalendar.get(Calendar.YEAR)
            val month = monthCalendar.get(Calendar.MONTH)
            val daysInMonth = monthCalendar.getActualMaximum(Calendar.DAY_OF_MONTH)

            val dayItems = mutableListOf<CalendarListItem.Day>()
            for (day in 1..daysInMonth) {
                val dayCalendar = monthCalendar.clone() as Calendar
                dayCalendar.set(Calendar.DAY_OF_MONTH, day)
                val dayStart = startOfDay(dayCalendar.timeInMillis)
                val dayEvents = eventsOnDay(events, dayStart)
                if (dayEvents.isNotEmpty()) {
                    dayItems.add(CalendarListItem.Day(dateMillis = dayStart, events = dayEvents))
                }
            }
            if (dayItems.isEmpty()) continue

            if (year != previousYear) {
                if (hasMonth) result.add(CalendarListItem.Year(year))
                previousYear = year
            }
            result.add(CalendarListItem.Month(year, month))
            result.addAll(dayItems)
            hasMonth = true
        }
        return result
    }

    private fun scrollToDate() {
        if (calendarAdapter.itemCount == 0) return
        val selectedStart = startOfDay(selectedDate.timeInMillis)
        val selectedCalendar = Calendar.getInstance().apply { timeInMillis = selectedStart }
        val targetYear = selectedCalendar.get(Calendar.YEAR)
        val targetMonth = selectedCalendar.get(Calendar.MONTH)

        var exact: Int? = null
        var monthPosition: Int? = null
        var nextDay: Int? = null

        for (index in 0 until calendarAdapter.itemCount) {
            when (val item = calendarAdapter.getItem(index)) {
                is CalendarListItem.Day -> {
                    if (item.dateMillis == selectedStart) {
                        exact = index
                        break
                    }
                    if (nextDay == null && item.dateMillis > selectedStart) nextDay = index
                }
                is CalendarListItem.Month -> {
                    if (monthPosition == null && item.year == targetYear && item.month == targetMonth) {
                        monthPosition = index
                    }
                }
                is CalendarListItem.Year -> Unit
                null -> break
            }
        }

        val position = exact ?: monthPosition ?: nextDay ?: return
        rvCalendar.post {
            rvCalendar.scrollToPosition(position)
            if (!gridExpanded) updateHeaderFromPosition(position)
        }
    }

    override fun onResume() {
        super.onResume()
        if (::calendarAdapter.isInitialized) viewModel.refresh()
    }

    companion object {
        private const val KEY_SELECTED_DATE = "calendar_selected_date"
        private const val KEY_DISPLAYED_MONTH = "calendar_displayed_month"
        private const val KEY_GRID_EXPANDED = "calendar_grid_expanded"
    }
}
