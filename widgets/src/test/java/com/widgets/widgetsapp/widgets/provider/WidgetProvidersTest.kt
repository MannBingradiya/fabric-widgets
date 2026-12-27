package com.widgets.widgetsapp.widgets.provider

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import com.widgets.widgetsapp.widgets.clock.ClockAnalog
import com.widgets.widgetsapp.widgets.clock.ClockAnalogProvider
import com.widgets.widgetsapp.widgets.clock.ClockDigital
import com.widgets.widgetsapp.widgets.clock.ClockDigitalProvider
import com.widgets.widgetsapp.widgets.ui.ClockAnalogWidget
import com.widgets.widgetsapp.widgets.ui.ClockDigitalWidget
import com.widgets.widgetsapp.widgets.ui.GlanceRefresher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetProvidersTest {
    private val app = RuntimeEnvironment.getApplication()

    @Test
    fun definitionsMapToTheirProvider() {
        ClockAnalog.DEFINITION_IDS.forEach {
            assertEquals(WidgetProviders.ANALOG, WidgetProviders.forDefinition(it))
        }
        ClockDigital.DEFINITION_IDS.forEach {
            assertEquals(WidgetProviders.DIGITAL, WidgetProviders.forDefinition(it))
        }
        assertNull(WidgetProviders.forDefinition("gone-0"))
        assertEquals(ClockAnalog.DEFINITION_ID, WidgetProviders.ANALOG.defaultDefinition)
        assertEquals(ClockDigital.DEFINITION_ID, WidgetProviders.DIGITAL.defaultDefinition)
    }

    @Test
    fun receiversAndWidgetsMatch() {
        assertEquals(
            WidgetProviders.DIGITAL,
            WidgetProviders.forReceiver(ClockDigitalProvider::class.java.name)
        )
        assertNull(WidgetProviders.forReceiver(null))
        assertTrue(WidgetProviders.ANALOG.widget() is ClockAnalogWidget)
        assertTrue(WidgetProviders.DIGITAL.widget() is ClockDigitalWidget)
        assertTrue(ClockDigitalProvider().glanceAppWidget is ClockDigitalWidget)
        assertTrue(ClockAnalogProvider().glanceAppWidget is ClockAnalogWidget)
    }

    @Test
    fun systemLookupReadsTheLauncherRecord() {
        val manager = shadowOf(AppWidgetManager.getInstance(app))
        val info = AppWidgetProviderInfo().apply {
            provider = ComponentName(app, ClockDigitalProvider::class.java)
        }
        manager.addInstalledProvider(info)
        manager.addBoundWidget(31, info)
        assertEquals(WidgetProviders.DIGITAL, SystemProviderLookup.of(app, 31))
        assertNull(SystemProviderLookup.of(app, 32))
    }

    @Test
    fun refresherSkipsAWidgetWithoutAProvider() = runBlocking {
        GlanceRefresher { _, _ -> null }.refresh(app, 5)
        GlanceRefresher { _, _ -> WidgetProviders.DIGITAL }.refresh(app, 5)
    }
}
