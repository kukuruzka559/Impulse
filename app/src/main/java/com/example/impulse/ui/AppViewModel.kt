package com.example.impulse.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.impulse.EventsApplication

sealed interface ScreenState<out T> {
    data object Loading : ScreenState<Nothing>
    data object Empty : ScreenState<Nothing>
    data class Success<T>(val data: T) : ScreenState<T>
    data class Error<T>(val message: String, val cachedData: T? = null) : ScreenState<T>
}

abstract class AppViewModel(application: Application) : AndroidViewModel(application) {
    protected val container = (application as EventsApplication).container
    protected fun Throwable.userMessage() = message?.takeIf(String::isNotBlank) ?: "Не удалось выполнить запрос."
    protected fun <T> ScreenState<T>.dataOrNull(): T? = when (this) {
        is ScreenState.Success -> data
        is ScreenState.Error -> cachedData
        else -> null
    }
}
