package com.example.impulse.ui.create_event

import androidx.lifecycle.ViewModel
import com.example.impulse.data.model.Event
import com.example.impulse.data.model.User
import com.example.impulse.data.repository.EventRepository
import com.example.impulse.data.source.fake.MockUser

class CreateEventViewModel : ViewModel() {
    fun generateId(): Long = EventRepository.generateId()
    fun addEvent(event: Event) = EventRepository.addEvent(event)
    fun getCurrentUser(): User = MockUser.currentUser
}
