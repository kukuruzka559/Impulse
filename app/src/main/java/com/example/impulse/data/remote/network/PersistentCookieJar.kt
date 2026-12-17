package com.example.impulse.data.remote.network

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class PersistentCookieJar(context: Context) : CookieJar {
    private data class StoredCookie(val origin: String, val value: String)

    private val gson = Gson()
    private val _sessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionExpired = _sessionExpired.asSharedFlow()
    private val listType = object : TypeToken<List<StoredCookie>>() {}.type
    private val preferences = try {
        EncryptedSharedPreferences.create(
            context,
            "impulse_http_cookies",
            MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (_: Exception) {
        context.getSharedPreferences("impulse_http_cookies_fallback", Context.MODE_PRIVATE)
    }

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val current = readCookies()
            .filter { it.second.expiresAt > System.currentTimeMillis() }
            .associateBy { key(it.second) }
            .toMutableMap()

        cookies.forEach { cookie ->
            val cookieKey = key(cookie)
            if (cookie.expiresAt <= System.currentTimeMillis()) {
                current.remove(cookieKey)
            } else {
                current[cookieKey] = StoredCookie(url.toString(), cookie.toString()) to cookie
            }
        }
        val storedList = current.values.map { it.first }
        preferences.edit().putString(COOKIES_KEY, gson.toJson(storedList)).apply()
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> = readCookies()
        .map { it.second }
        .filter { it.expiresAt > System.currentTimeMillis() && it.matches(url) }

    @Synchronized
    fun clear() {
        preferences.edit().remove(COOKIES_KEY).apply()
    }

    fun notifyUnauthorized() {
        clear()
        _sessionExpired.tryEmit(Unit)
    }

    private fun readCookies(): List<Pair<StoredCookie, Cookie>> {
        val encoded = preferences.getString(COOKIES_KEY, null) ?: return emptyList()
        val stored: List<StoredCookie> = runCatching { gson.fromJson<List<StoredCookie>>(encoded, listType) }.getOrNull() ?: return emptyList()
        return stored.mapNotNull { item ->
            item.origin.toHttpUrlOrNull()?.let { origin ->
                Cookie.parse(origin, item.value)?.let { cookie -> item to cookie }
            }
        }
    }

    private fun key(cookie: Cookie) = "${cookie.name}|${cookie.domain}|${cookie.path}"

    private companion object {
        const val COOKIES_KEY = "cookies"
    }
}
