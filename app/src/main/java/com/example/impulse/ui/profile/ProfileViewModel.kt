package com.example.impulse.ui.profile

import androidx.lifecycle.ViewModel
import com.example.impulse.data.model.Event
import com.example.impulse.data.model.News
import com.example.impulse.data.model.User
import com.example.impulse.data.source.fake.MockNews
import com.example.impulse.data.source.fake.MockUser
import com.example.impulse.data.repository.EventRepository

class ProfileViewModel : ViewModel() {
    fun getUser(): User = MockUser.currentUser.copy(events = EventRepository.getEventsByAuthor(MockUser.currentUser.id))
    fun getNews(authorId: Long): List<News> = MockNews.getNewsByAuthor(authorId)
    fun getEvents(authorId: Long): List<Event> = EventRepository.getEventsByAuthor(authorId)
}
