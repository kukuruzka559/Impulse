package com.example.impulse

import android.app.Application
import com.yandex.mapkit.MapKitFactory

class EventsApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        MapKitFactory.setApiKey(BuildConfig.MAPKIT_API_KEY)
        MapKitFactory.initialize(this)
    }
}