package com.example.impulse.ui.calendar

import androidx.lifecycle.ViewModel
import com.example.impulse.data.model.Event
import com.example.impulse.data.repository.EventRepository

class CalendarViewModel : ViewModel() {
    fun getEvents(): List<Event> = EventRepository.getAllEvents()
}
