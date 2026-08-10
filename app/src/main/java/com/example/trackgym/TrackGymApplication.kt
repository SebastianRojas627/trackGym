package com.example.trackgym

import android.app.Application
import com.example.trackgym.di.AppContainer

class TrackGymApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
