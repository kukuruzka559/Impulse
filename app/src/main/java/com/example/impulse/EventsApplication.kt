package com.example.impulse

import android.app.Application
import com.example.impulse.di.AppContainer
import com.yandex.mapkit.MapKitFactory

class EventsApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()

        container = AppContainer(this)

        MapKitFactory.setApiKey(BuildConfig.MAPKIT_API_KEY)
        MapKitFactory.initialize(this)
    }
}
