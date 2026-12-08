package com.yupay.app

import android.app.Application
import com.yupay.app.di.AppContainer

class YupayApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationContext)
        container.startSync()
    }
}
