package com.example.impulse.ui.map

import androidx.lifecycle.ViewModel
import com.example.impulse.data.model.Event
import com.example.impulse.data.repository.EventRepository

class MapViewModel : ViewModel() {
    fun getEvents(): List<Event> = EventRepository.getAllEvents()
}
