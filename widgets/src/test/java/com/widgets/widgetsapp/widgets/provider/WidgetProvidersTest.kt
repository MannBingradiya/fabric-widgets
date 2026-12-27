package com.widgets.widgetsapp.widgets.provider

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import com.widgets.widgetsapp.core.fabric.engine.PatchShape
import com.widgets.widgetsapp.widgets.battery.BatteryDots
import com.widgets.widgetsapp.widgets.battery.BatteryDotsProvider
import com.widgets.widgetsapp.widgets.battery.BatteryRing
import com.widgets.widgetsapp.widgets.battery.BatteryRingProvider
import com.widgets.widgetsapp.widgets.calendar.CalendarOval
import com.widgets.widgetsapp.widgets.calendar.CalendarVertical
import com.widgets.widgetsapp.widgets.calendar.CalendarVerticalProvider
import com.widgets.widgetsapp.widgets.clock.ClockAnalog
import com.widgets.widgetsapp.widgets.clock.ClockAnalogProvider
import com.widgets.widgetsapp.widgets.clock.ClockDigital
import com.widgets.widgetsapp.widgets.clock.ClockDigitalProvider
import com.widgets.widgetsapp.widgets.clock.ClockOval
import com.widgets.widgetsapp.widgets.clock.ClockOvalProvider
import com.widgets.widgetsapp.widgets.shortcut.AppShortcut
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutProvider
import com.widgets.widgetsapp.widgets.ui.AppShortcutWidget
import com.widgets.widgetsapp.widgets.ui.BatteryDotsWidget
import com.widgets.widgetsapp.widgets.ui.BatteryRingWidget
import com.widgets.widgetsapp.widgets.ui.CalendarVerticalWidget
import com.widgets.widgetsapp.widgets.ui.ClockAnalogWidget
import com.widgets.widgetsapp.widgets.ui.ClockDigitalWidget
import com.widgets.widgetsapp.widgets.ui.ClockOvalWidget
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
        assertEquals(WidgetProviders.OVAL, WidgetProviders.forDefinition(ClockOval.DEFINITION_ID))
        assertEquals(
            WidgetProviders.OVAL,
            WidgetProviders.forDefinition(CalendarOval.DEFINITION_ID)
        )
        assertEquals(
            WidgetProviders.CALENDAR_VERTICAL,
            WidgetProviders.forDefinition(CalendarVertical.DEFINITION_ID)
        )
        assertTrue(WidgetProviders.CALENDAR_VERTICAL.widget() is CalendarVerticalWidget)
        assertTrue(CalendarVerticalProvider().glanceAppWidget is CalendarVerticalWidget)
        assertEquals(
            WidgetProviders.BATTERY_RING,
            WidgetProviders.forDefinition(BatteryRing.DEFINITION_ID)
        )
        assertEquals(
            WidgetProviders.BATTERY_DOTS,
            WidgetProviders.forDefinition(BatteryDots.DEFINITION_ID)
        )
        assertTrue(BatteryRingProvider().glanceAppWidget is BatteryRingWidget)
        assertTrue(BatteryDotsProvider().glanceAppWidget is BatteryDotsWidget)
        assertTrue(WidgetProviders.BATTERY_DOTS.widget() is BatteryDotsWidget)
        assertTrue(WidgetProviders.BATTERY_RING.widget() is BatteryRingWidget)
        assertEquals(
            WidgetProviders.APP_SHORTCUT,
            WidgetProviders.forDefinition(AppShortcut.DEFINITION_ID)
        )
        assertTrue(AppShortcutProvider().glanceAppWidget is AppShortcutWidget)
        assertTrue(WidgetProviders.APP_SHORTCUT.widget() is AppShortcutWidget)
        assertNull(WidgetProviders.forDefinition("gone-0"))
        assertEquals(PatchShape.PILL, WidgetProviders.OVAL.shape)
        assertEquals(PatchShape.ROUNDED_RECT, WidgetProviders.ANALOG.shape)
        assertEquals(PatchShape.ROUNDED_RECT, WidgetProviders.DIGITAL.shape)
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
        assertTrue(WidgetProviders.OVAL.widget() is ClockOvalWidget)
        assertTrue(ClockOvalProvider().glanceAppWidget is ClockOvalWidget)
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
