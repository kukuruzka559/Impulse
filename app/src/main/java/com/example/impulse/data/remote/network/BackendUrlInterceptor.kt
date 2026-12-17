package com.example.impulse.data.remote.network

import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.concurrent.atomic.AtomicReference

class BackendUrlInterceptor(initialUrl: String) : Interceptor {
    private val baseUrl = AtomicReference(initialUrl.normalizedBaseUrl())

    fun updateBaseUrl(value: String) {
        baseUrl.set(value.normalizedBaseUrl())
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val target: HttpUrl = baseUrl.get()
        val request = chain.request()
        val rewritten = request.newBuilder()
            .url(request.url.newBuilder().scheme(target.scheme).host(target.host).port(target.port).build())
            .build()
        return chain.proceed(rewritten)
    }

    private fun String.normalizedBaseUrl(): HttpUrl =
        trim().let { if (it.endsWith('/')) it else "$it/" }.toHttpUrl()
}
