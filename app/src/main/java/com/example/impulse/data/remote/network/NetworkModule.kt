package com.example.impulse.data.remote.network

import android.content.Context
import com.example.impulse.BuildConfig
import com.example.impulse.data.remote.api.AuthApi
import com.example.impulse.data.remote.api.CalendarApi
import com.example.impulse.data.remote.api.ChatApi
import com.example.impulse.data.remote.api.EventApi
import com.example.impulse.data.remote.api.MessageApi
import com.example.impulse.data.remote.api.NewsApi
import com.example.impulse.data.remote.api.UserApi
import com.example.impulse.data.remote.api.YandexGeocoderApi
import com.example.impulse.data.remote.dto.ApiErrorDto
import com.example.impulse.data.settings.AppSettingsStore
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Cookie
import okhttp3.HttpUrl
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class NetworkModule(context: Context, private val cookieJar: PersistentCookieJar, settings: AppSettingsStore) {
    private val settingsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val backendUrlInterceptor = BackendUrlInterceptor(BuildConfig.API_BASE_URL)
    val gson: Gson = GsonBuilder().create()
    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .addInterceptor(backendUrlInterceptor)
        .addInterceptor { chain ->
            val response = chain.proceed(chain.request())
            if (response.code == 401) cookieJar.notifyUnauthorized()
            response
        }
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL.normalized())
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()

    val authApi: AuthApi = retrofit.create(AuthApi::class.java)
    val userApi: UserApi = retrofit.create(UserApi::class.java)
    val eventApi: EventApi = retrofit.create(EventApi::class.java)
    val calendarApi: CalendarApi = retrofit.create(CalendarApi::class.java)
    val newsApi: NewsApi = retrofit.create(NewsApi::class.java)
    val chatApi: ChatApi = retrofit.create(ChatApi::class.java)
    val messageApi: MessageApi = retrofit.create(MessageApi::class.java)
    val geocoderApi: YandexGeocoderApi = Retrofit.Builder()
        .baseUrl("https://geocode-maps.yandex.ru/")
        .client(OkHttpClient.Builder().build())
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()
        .create(YandexGeocoderApi::class.java)

    init {
        settingsScope.launch { settings.backendBaseUrl.collect(backendUrlInterceptor::updateBaseUrl) }
    }

    fun resolveImageUrl(value: String): HttpUrl? = backendUrlInterceptor.resolveImageUrl(value)

    fun cookiesFor(url: HttpUrl): List<Cookie> = cookieJar.loadForRequest(url)

    private fun String.normalized() = trim().let { if (it.endsWith('/')) it else "$it/" }
}
