package com.crux.auto

import android.app.Application
import com.crux.core.CruxCore

class CruxAutoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        CruxCore.init(this, !BuildConfig.IS_POWER_BUILD)
        container = AppContainer(this)
    }
}
