package com.widgets.widgetsapp

import android.app.Application
import android.content.pm.ApplicationInfo
import com.widgets.widgetsapp.logging.LogSetup
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class FabricApp : Application() {
    override fun onCreate() {
        super.onCreate()
        LogSetup.plant(debuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
    }
}
