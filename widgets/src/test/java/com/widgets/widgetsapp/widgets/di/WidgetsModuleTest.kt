package com.widgets.widgetsapp.widgets.di

import com.widgets.widgetsapp.widgets.provider.SystemProviderLookup
import com.widgets.widgetsapp.widgets.ui.GlanceRefresher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetsModuleTest {
    private val app = RuntimeEnvironment.getApplication()

    @Test
    fun rendererIsCreatedWithTheBundledTiles() {
        assertNotNull(WidgetsModule.renderer(app))
        assertEquals(0, WidgetsModule.renderer(app).cachedBytes)
    }

    @Test
    fun refresherIsGlance() {
        assertEquals(GlanceRefresher.SYSTEM, WidgetsModule.refresher())
        assertEquals(SystemProviderLookup, WidgetsModule.providers())
    }

    @Test
    fun registryIsReadFromTheBundledAsset() {
        assertNotNull(WidgetsModule.registry(app).get("clock-an0"))
    }

    @Test
    fun entryPointNeedsTheHiltApplicationUnlessOverridden() {
        WidgetEntryPoint.override = null
        assertThrows(IllegalStateException::class.java) { WidgetEntryPoint.get(app) }
    }
}
