package com.example.impulse.ui.calendar

import android.content.Context
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.impulse.R
import com.example.impulse.domain.model.Event
import java.util.Calendar

class MonthGridView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    var onDayClick: ((Long) -> Unit)? = null

    private data class Cell(val root: View, val day: TextView, val dot: View)

    private val cells = mutableListOf<Cell>()
    private val dayStarts = LongArray(CELL_COUNT)

    init {
        orientation = VERTICAL
        buildWeekdayHeader()
        repeat(ROWS) { buildWeekRow() }
    }

    fun setMonth(
        year: Int,
        month: Int,
        selectedDayMillis: Long?,
        events: List<Event>
    ) {
        val monthCalendar = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val offset = (monthCalendar.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + DAYS_IN_WEEK) % DAYS_IN_WEEK
        val gridStart = (monthCalendar.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, -offset)
        }
        val today = startOfDay(System.currentTimeMillis())
        val selectedStart = selectedDayMillis?.let(::startOfDay)
        val normalColor = ContextCompat.getColor(context, R.color.color_dark_gray)
        val otherMonthColor = ContextCompat.getColor(context, R.color.color_gray)
        val selectedColor = ContextCompat.getColor(context, R.color.color_accent_blue)
        val todayColor = ContextCompat.getColor(context, R.color.color_white)

        for (index in 0 until CELL_COUNT) {
            val dayCalendar = (gridStart.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, index)
            }
            val dayStart = startOfDay(dayCalendar.timeInMillis)
            dayStarts[index] = dayStart

            val cell = cells[index]
            val dayNumber = dayCalendar.get(Calendar.DAY_OF_MONTH)
            cell.day.text = dayNumber.toString()

            val inMonth = dayCalendar.get(Calendar.YEAR) == year &&
                dayCalendar.get(Calendar.MONTH) == month
            val isToday = dayStart == today
            val isSelected = selectedStart != null && dayStart == selectedStart

            when {
                isToday -> {
                    cell.day.setBackgroundResource(R.drawable.bg_calendar_today)
                    cell.day.setTextColor(todayColor)
                }
                isSelected -> {
                    cell.day.setBackgroundResource(R.drawable.bg_calendar_selected_day)
                    cell.day.setTextColor(selectedColor)
                }
                else -> {
                    cell.day.background = null
                    cell.day.setTextColor(if (inMonth) normalColor else otherMonthColor)
                }
            }

            val hasEvents = events.any { event ->
                val eventEnd = maxOf(event.endAtMillis, event.startAtMillis + 1)
                event.startAtMillis < addDays(dayStart, 1) && eventEnd > dayStart
            }
            cell.dot.visibility = if (hasEvents) View.VISIBLE else View.INVISIBLE
            cell.root.contentDescription = buildString {
                append(dayNumber)
                if (!inMonth) append(", соседний месяц")
                if (isToday) append(", сегодня")
                if (hasEvents) append(", есть мероприятия")
            }
        }
    }

    private fun buildWeekdayHeader() {
        val row = LinearLayout(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            orientation = HORIZONTAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        WEEKDAYS.forEach { title ->
            row.addView(TextView(context).apply {
                layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
                gravity = Gravity.CENTER
                text = title
                setTextColor(ContextCompat.getColor(context, R.color.color_dark_gray))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            })
        }
        addView(row)
    }

    private fun buildWeekRow() {
        val row = LinearLayout(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            orientation = HORIZONTAL
            setPadding(dp(8), 0, dp(8), 0)
        }
        val inflater = LayoutInflater.from(context)
        repeat(DAYS_IN_WEEK) {
            val cellRoot = inflater.inflate(R.layout.item_calendar_grid_day, row, false)
            val index = cells.size
            cellRoot.setOnClickListener {
                val dayStart = dayStarts[index]
                if (dayStart != 0L) onDayClick?.invoke(dayStart)
            }
            cells.add(
                Cell(
                    root = cellRoot,
                    day = cellRoot.findViewById(R.id.tvGridDay),
                    dot = cellRoot.findViewById(R.id.dotGridEvent)
                )
            )
            row.addView(cellRoot)
        }
        addView(row)
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    companion object {
        private const val DAYS_IN_WEEK = 7
        private const val ROWS = 6
        private const val CELL_COUNT = DAYS_IN_WEEK * ROWS
        private val WEEKDAYS = listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС")
    }
}
