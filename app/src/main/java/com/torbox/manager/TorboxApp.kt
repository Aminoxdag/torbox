package com.torbox.manager

import android.app.Application
import com.torbox.manager.di.AppContainer

class TorboxApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
