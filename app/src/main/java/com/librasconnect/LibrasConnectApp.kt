package com.librasconnect

import android.app.Application
import com.librasconnect.di.AppContainer

class LibrasConnectApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationContext)
    }

    override fun onTerminate() {
        super.onTerminate()
        container.close()
    }
}
