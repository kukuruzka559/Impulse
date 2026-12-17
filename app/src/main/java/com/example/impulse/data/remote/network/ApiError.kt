package com.example.impulse.data.remote.network

import com.example.impulse.data.remote.dto.ApiErrorDto
import com.google.gson.Gson
import retrofit2.HttpException
import java.io.IOException

class ApiError(val statusCode: Int?, override val message: String, cause: Throwable? = null) : Exception(message, cause)

suspend fun <T> apiRequest(gson: Gson, request: suspend () -> T): T = try {
    request()
} catch (error: HttpException) {
    val body = runCatching { error.response()?.errorBody()?.string() }.getOrNull()
    val message = body?.let { runCatching { gson.fromJson(it, ApiErrorDto::class.java)?.message }.getOrNull() }
        ?.takeIf { it.isNotBlank() }
        ?: when (error.code()) {
            401 -> "Сессия закончилась. Войдите снова."
            403 -> "Недостаточно прав для этого действия."
            409 -> "Действие уже выполнено или конфликтует с текущими данными."
            else -> "Ошибка сервера (${error.code()})."
        }
    throw ApiError(error.code(), message, error)
} catch (error: IOException) {
    throw ApiError(null, "Нет соединения с сервером. Проверьте сеть и адрес backend.", error)
} catch (error: Exception) {
    if (error is ApiError) throw error
    throw ApiError(null, "Не удалось обработать ответ сервера.", error)
}
