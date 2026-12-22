package com.example.impulse.ui.create_event

import android.app.Application
import com.example.impulse.BuildConfig
import androidx.lifecycle.viewModelScope
import com.example.impulse.data.remote.dto.EventRequestDto
import com.example.impulse.domain.model.Event
import com.example.impulse.domain.model.EventCreationResult
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.MultipartBody

class CreateEventViewModel(application: Application) : AppViewModel(application) {
    private val geocoderApi = container.geocoderApi
    private val _createdEvent = MutableStateFlow<ScreenState<EventCreationResult>>(ScreenState.Empty)
    val createdEvent: StateFlow<ScreenState<EventCreationResult>> = _createdEvent
    private val _updatedEvent = MutableStateFlow<ScreenState<Event>>(ScreenState.Empty)
    val updatedEvent: StateFlow<ScreenState<Event>> = _updatedEvent
    private val _deletedEvent = MutableStateFlow<ScreenState<Unit>>(ScreenState.Empty)
    val deletedEvent: StateFlow<ScreenState<Unit>> = _deletedEvent

    suspend fun coordinatesFor(address: String): Pair<Double, Double>? {
        if (address.isBlank()) return null
        check(BuildConfig.GEOCODER_API_KEY.isNotBlank()) { "Не настроен ключ Яндекс Геокодера" }
        val response = geocoderApi.geocode(BuildConfig.GEOCODER_API_KEY, address)
        val members = response.getAsJsonObject("response")
            ?.getAsJsonObject("GeoObjectCollection")
            ?.getAsJsonArray("featureMember")
        val pos = members?.firstOrNull()?.asJsonObject
            ?.getAsJsonObject("GeoObject")?.getAsJsonObject("Point")
            ?.get("pos")?.asString
            ?: throw IllegalArgumentException("Не удалось найти адрес на карте")
        val values = pos.split(Regex("\\s+"))
        require(values.size == 2) { "Яндекс Геокодер вернул некорректные координаты" }
        return values[1].toDouble() to values[0].toDouble()
    }

    fun create(request: EventRequestDto, coverFile: MultipartBody.Part?) {
        _createdEvent.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.eventRepository.create(request, coverFile) }
                .onSuccess { _createdEvent.value = ScreenState.Success(it) }
                .onFailure { _createdEvent.value = ScreenState.Error(it.userMessage()) }
        }
    }

    fun update(id: Long, request: EventRequestDto, coverFile: MultipartBody.Part?) {
        _updatedEvent.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.eventRepository.update(id, request, coverFile) }
                .onSuccess { _updatedEvent.value = ScreenState.Success(it) }
                .onFailure { _updatedEvent.value = ScreenState.Error(it.userMessage()) }
        }
    }

    fun delete(id: Long) {
        _deletedEvent.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.eventRepository.delete(id) }
                .onSuccess { _deletedEvent.value = ScreenState.Success(Unit) }
                .onFailure { _deletedEvent.value = ScreenState.Error(it.userMessage()) }
        }
    }
}
