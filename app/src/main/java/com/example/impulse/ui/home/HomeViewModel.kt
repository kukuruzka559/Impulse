package com.example.impulse.ui.home

import androidx.lifecycle.ViewModel
import com.example.impulse.data.model.Event
import com.example.impulse.data.repository.EventRepository
import com.example.impulse.data.source.fake.FakeUpcomingEvents

class HomeViewModel : ViewModel() {
    fun getEvents(): List<Event> = EventRepository.getAllEvents()

    fun getUpcomingEvents() = FakeUpcomingEvents.items
}
