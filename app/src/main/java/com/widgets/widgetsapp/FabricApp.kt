package com.widgets.widgetsapp

import android.app.Application
import android.content.pm.ApplicationInfo
import com.widgets.widgetsapp.logging.LogSetup
import com.widgets.widgetsapp.widgets.lifecycle.MaintenanceWork
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class FabricApp : Application() {
    override fun onCreate() {
        super.onCreate()
        LogSetup.plant(debuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
        // K1 (#148): the daily clean-up; a queued one is kept, so this is cheap on every start.
        MaintenanceWork.schedule(this)
    }
}
