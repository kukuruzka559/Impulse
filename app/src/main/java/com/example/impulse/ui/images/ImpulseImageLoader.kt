package com.example.impulse.ui.images

import android.graphics.drawable.Drawable
import android.util.Log
import android.widget.ImageView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.LazyHeaders
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.example.impulse.EventsApplication

fun ImageView.loadImpulseImage(url: String?, placeholder: Int, circleCrop: Boolean = false) {
    if (url.isNullOrBlank()) {
        Glide.with(this).clear(this)
        setImageResource(placeholder)
        return
    }

    val network = (context.applicationContext as? EventsApplication)?.container?.network
    val resolvedUrl = network?.resolveImageUrl(url)
    if (resolvedUrl == null) {
        Log.w(TAG, "Cannot resolve image URL: $url")
        Glide.with(this).clear(this)
        setImageResource(placeholder)
        return
    }

    val cookies = network.cookiesFor(resolvedUrl)
    val model = if (cookies.isEmpty()) {
        GlideUrl(resolvedUrl.toString())
    } else {
        val cookieHeader = cookies.joinToString("; ") { "${it.name}=${it.value}" }
        GlideUrl(
            resolvedUrl.toString(),
            LazyHeaders.Builder().addHeader("Cookie", cookieHeader).build()
        )
    }

    val request = Glide.with(this)
        .asDrawable()
        .load(model)
        .placeholder(placeholder)
        .error(placeholder)
        .listener(object : RequestListener<Drawable> {
            override fun onLoadFailed(
                e: GlideException?,
                model: Any?,
                target: Target<Drawable>?,
                isFirstResource: Boolean
            ): Boolean {
                Log.e(TAG, "Image request failed: $resolvedUrl; ${e?.rootCauses?.joinToString { it.message.orEmpty() }}", e)
                return false
            }

            override fun onResourceReady(
                resource: Drawable,
                model: Any?,
                target: Target<Drawable>?,
                dataSource: DataSource,
                isFirstResource: Boolean
            ): Boolean = false
        })

    if (circleCrop) request.circleCrop()
    request.into(this)
}

private const val TAG = "ImpulseImages"
