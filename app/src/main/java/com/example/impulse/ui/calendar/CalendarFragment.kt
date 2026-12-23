
package com.example.impulse.ui.calendar

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.launch

class CalendarFragment : Fragment(R.layout.fragment_calendar) {

    private lateinit var rvCalendar: RecyclerView
    private lateinit var tvSelectedMonth: TextView
    private lateinit var tvCalendarStatus: TextView

    private lateinit var calendarAdapter: CalendarAdapter

    private var selectedDate = Calendar.getInstance()

    private val today = Calendar.getInstance()
    private val viewModel: CalendarViewModel by viewModels()
    private var currentEvents: List<Event> = emptyList()
    private var searchQuery = ""

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        searchQuery = savedInstanceState?.getString("calendarSearchQuery").orEmpty()
        rvCalendar = view.findViewById(R.id.rvCalendar)
        tvSelectedMonth = view.findViewById(R.id.tvSelectedMonth)
        tvCalendarStatus = view.findViewById(R.id.tvCalendarStatus)

        setupRecyclerView()
        setupDatePicker()
        setupAddButton()
        setupScrollListener()

        refreshCalendar(scrollToSelectedDate = true)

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
                    refreshCalendar()
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        if (searchQuery == query) return
        searchQuery = query
        if (!::calendarAdapter.isInitialized) return
        if (searchQuery.isBlank()) {
            refreshCalendar(scrollToSelectedDate = true)
        } else {
            refreshCalendar()
            scrollToFirstMatchingEvent()
        }
    }

    val currentSearchQuery: String get() = searchQuery

    private fun setupRecyclerView() {

        calendarAdapter = CalendarAdapter(::removeEventFromCalendar)

        rvCalendar.layoutManager =
            LinearLayoutManager(requireContext())

        rvCalendar.adapter = calendarAdapter
    }

    private fun removeEventFromCalendar(event: Event) {
        viewLifecycleOwner.lifecycleScope.launch {
            val result = runCatching { viewModel.removeFromCalendar(event) }
            if (!isAdded) return@launch

            val message = result.fold(
                onSuccess = { isAuthor ->
                    if (isAuthor) R.string.event_deleted else R.string.event_removed_from_calendar
                },
                onFailure = { R.string.event_remove_failed }
            )
            Toast.makeText(
                requireContext(),
                result.exceptionOrNull()?.message ?: getString(message),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun setupDatePicker() {

        tvSelectedMonth.setOnClickListener {
            showDatePicker()
        }
    }

    private fun showDatePicker() {

        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Выберите дату")
            .setSelection(toUtcDate(selectedDate))
            .build()

        picker.addOnPositiveButtonClickListener { selection ->

            val utcCalendar = Calendar.getInstance(
                TimeZone.getTimeZone("UTC")
            ).apply {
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

            refreshCalendar(scrollToSelectedDate = true)
        }

        picker.show(
            parentFragmentManager,
            "CALENDAR_DATE_PICKER"
        )
    }

    private fun toUtcDate(calendar: Calendar): Long {

        return Calendar.getInstance(
            TimeZone.getTimeZone("UTC")
        ).apply {
            clear()

            set(
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            )
        }.timeInMillis
    }

    private fun setupAddButton() {

        requireView()
            .findViewById<View>(R.id.btnAddEvent)
            .setOnClickListener {

                findNavController().navigate(
                    R.id.action_calendarFragment_to_createEventFragment
                )
            }
    }

    private fun setupScrollListener() {

        rvCalendar.addOnScrollListener(
            object : RecyclerView.OnScrollListener() {

                override fun onScrolled(
                    recyclerView: RecyclerView,
                    dx: Int,
                    dy: Int
                ) {
                    super.onScrolled(recyclerView, dx, dy)

                    val layoutManager =
                        recyclerView.layoutManager as LinearLayoutManager

                    val position =
                        layoutManager.findFirstVisibleItemPosition()

                    if (position != RecyclerView.NO_POSITION) {
                        updateHeader(position)
                    }
                }
            }
        )
    }

    private fun updateHeader(position: Int) {

        val item = calendarAdapter.getItem(position)
            ?: return

        val calendar = when (item) {

            is CalendarListItem.Day -> {
                Calendar.getInstance().apply {
                    timeInMillis = item.dateMillis
                }
            }

            is CalendarListItem.Month -> {
                Calendar.getInstance().apply {
                    set(Calendar.YEAR, item.year)
                    set(Calendar.MONTH, item.month)
                }
            }

            is CalendarListItem.Year -> {
                return
            }
        }

        val formatter = SimpleDateFormat(
            "LLLL, yyyy",
            Locale("ru")
        )

        tvSelectedMonth.text = formatter
            .format(calendar.time)
            .replaceFirstChar { it.uppercase() }
    }

    private fun refreshCalendar(
        scrollToSelectedDate: Boolean = false
    ) {

        val query = searchQuery.trim()
        val status = if (query.isNotBlank() && filterCalendarEvents(currentEvents, query).isEmpty()) {
            "По запросу «$query» ничего не найдено"
        } else {
            null
        }
        tvCalendarStatus.text = status.orEmpty()
        tvCalendarStatus.visibility = if (status == null) View.GONE else View.VISIBLE

        val items = buildCalendarItems(currentEvents)

        calendarAdapter.submitList(items)

        if (scrollToSelectedDate) {
            scrollToDate()
        }
    }

    private fun buildCalendarItems(
        events: List<Event>
    ): List<CalendarListItem> {

        val matchingEvents = filterCalendarEvents(events, searchQuery)
        val result = mutableListOf<CalendarListItem>()

        val startCalendar = selectedDate.clone() as Calendar

        startCalendar.set(Calendar.DAY_OF_MONTH, 1)
        startCalendar.set(Calendar.HOUR_OF_DAY, 0)
        startCalendar.set(Calendar.MINUTE, 0)
        startCalendar.set(Calendar.SECOND, 0)
        startCalendar.set(Calendar.MILLISECOND, 0)

        var previousYear = -1

        // Показываем 12 месяцев, начиная с выбранного
        for (monthOffset in 0 until 12) {

            val monthCalendar =
                startCalendar.clone() as Calendar

            monthCalendar.add(Calendar.MONTH, monthOffset)

            val year = monthCalendar.get(Calendar.YEAR)
            val month = monthCalendar.get(Calendar.MONTH)

            if (year != previousYear) {

                result.add(
                    CalendarListItem.Year(year)
                )

                previousYear = year
            }

            result.add(
                CalendarListItem.Month(year, month)
            )

            val daysInMonth =
                monthCalendar.getActualMaximum(
                    Calendar.DAY_OF_MONTH
                )

            for (day in 1..daysInMonth) {

                val dayCalendar =
                    monthCalendar.clone() as Calendar

                dayCalendar.set(Calendar.DAY_OF_MONTH, day)

                dayCalendar.set(Calendar.HOUR_OF_DAY, 0)
                dayCalendar.set(Calendar.MINUTE, 0)
                dayCalendar.set(Calendar.SECOND, 0)
                dayCalendar.set(Calendar.MILLISECOND, 0)

                val dayStart = dayCalendar.timeInMillis

                val nextDay = dayCalendar.clone() as Calendar
                nextDay.add(Calendar.DAY_OF_MONTH, 1)

                val dayEnd = nextDay.timeInMillis

                val dayEvents = matchingEvents
                    .filter { event ->
                        event.startAtMillis < dayEnd &&
                                event.endAtMillis > dayStart
                    }
                    .sortedBy { it.startAtMillis }

                result.add(
                    CalendarListItem.Day(
                        dateMillis = dayStart,
                        events = dayEvents
                    )
                )
            }
        }

        return result
    }

    private fun scrollToFirstMatchingEvent() {

        val position = (0 until calendarAdapter.itemCount)
            .firstOrNull { index ->
                val item = calendarAdapter.getItem(index)
                item is CalendarListItem.Day && item.events.isNotEmpty()
            } ?: return

        rvCalendar.post {
            rvCalendar.scrollToPosition(position)
            updateHeader(position)
        }
    }

    private fun scrollToDate() {

        val targetTime = selectedDate.timeInMillis

        val position = (0 until calendarAdapter.itemCount)
            .firstOrNull { index ->

                val item = calendarAdapter.getItem(index)

                item is CalendarListItem.Day &&
                        item.dateMillis == targetTime
            }

        if (position != null) {

            rvCalendar.post {
                rvCalendar.scrollToPosition(position)
                updateHeader(position)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("calendarSearchQuery", searchQuery)
    }

    override fun onResume() {
        super.onResume()

        if (::calendarAdapter.isInitialized) viewModel.refresh()
    }
}
