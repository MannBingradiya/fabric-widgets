package com.widgets.widgetsapp.core.data.settings

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsModuleTest {
    @Test
    fun providesARepositoryOnTheAppStore(): Unit = runBlocking {
        val store = SettingsModule.settingsStore(RuntimeEnvironment.getApplication())
        val repository = SettingsModule.settingsRepository(store)
        assertEquals(AppSettings(), repository.settings.first())
    }
}
