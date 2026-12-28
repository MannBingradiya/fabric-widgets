package com.widgets.widgetsapp.widgets.registry

import com.widgets.widgetsapp.widgets.battery.BatteryDots
import com.widgets.widgetsapp.widgets.battery.BatteryRing
import com.widgets.widgetsapp.widgets.calendar.CalendarOval
import com.widgets.widgetsapp.widgets.calendar.CalendarVertical
import com.widgets.widgetsapp.widgets.clock.ClockAnalog
import com.widgets.widgetsapp.widgets.clock.ClockDigital
import com.widgets.widgetsapp.widgets.clock.ClockOval
import com.widgets.widgetsapp.widgets.provider.WidgetProviders
import com.widgets.widgetsapp.widgets.shortcut.AppShortcut
import com.widgets.widgetsapp.widgets.weather.WeatherForecast
import com.widgets.widgetsapp.widgets.weather.WeatherNow
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetDefinitionRegistryTest {
    private val bundled = WidgetDefinitionRegistry.parse(
        File("src/main/assets/${WidgetDefinitionRegistry.ASSET}").readText()
    )

    private fun definition(id: String, category: String = "clock", wave: String = "v0.9") =
        WidgetDefinition(
            id = id,
            name = id,
            category = category,
            family = "analog_clock",
            providerKey = "P",
            supportedSizes = listOf("2x2"),
            materials = listOf("linen"),
            appearances = listOf("light"),
            configSchemaVersion = 1,
            dataSource = "system_time",
            updatePolicy = "system_driven",
            tier = DefinitionTier.FREE,
            wave = wave
        )

    @Test
    fun bundledCatalogueHoldsTheClocks() {
        assertEquals(
            ClockAnalog.DEFINITION_IDS + ClockDigital.DEFINITION_IDS + ClockOval.DEFINITION_ID +
                CalendarVertical.DEFINITION_ID + CalendarOval.DEFINITION_ID +
                BatteryRing.DEFINITION_ID + BatteryDots.DEFINITION_ID +
                WeatherNow.DEFINITION_ID + WeatherForecast.DEFINITION_ID +
                AppShortcut.DEFINITION_ID,
            bundled.all().map { it.id }
        )
        ClockAnalog.DEFINITION_IDS.forEach { id ->
            val clock = checkNotNull(bundled.get(id))
            assertEquals(ClockAnalog.PROVIDER_KEY, clock.providerKey)
            assertEquals(listOf(ClockAnalog.SIZE_CLASS), clock.supportedSizes)
            assertEquals(DefinitionTier.FREE, clock.tier)
            assertEquals("analog_clock", clock.family)
            assertEquals(emptyList<String>(), clock.capabilities)
        }
        ClockDigital.DEFINITION_IDS.forEach { id ->
            val clock = checkNotNull(bundled.get(id))
            assertEquals(ClockDigital.PROVIDER_KEY, clock.providerKey)
            assertEquals(listOf(ClockDigital.SIZE_CLASS), clock.supportedSizes)
            assertEquals(DefinitionTier.FREE, clock.tier)
            assertEquals("digital_clock", clock.family)
        }
        val oval = checkNotNull(bundled.get(ClockOval.DEFINITION_ID))
        assertEquals(ClockOval.PROVIDER_KEY, oval.providerKey)
        assertEquals(listOf(ClockOval.SIZE_CLASS), oval.supportedSizes)
        assertEquals("oval_clock", oval.family)
        val vertical = checkNotNull(bundled.get(CalendarVertical.DEFINITION_ID))
        assertEquals(CalendarVertical.PROVIDER_KEY, vertical.providerKey)
        assertEquals(listOf("2x3"), vertical.supportedSizes)
        val ovalCalendar = checkNotNull(bundled.get(CalendarOval.DEFINITION_ID))
        assertEquals(ClockOval.PROVIDER_KEY, ovalCalendar.providerKey)
        listOf(vertical, ovalCalendar).forEach {
            assertEquals("calendar", it.category)
            assertEquals(emptyList<String>(), it.capabilities)
        }
        listOf(BatteryRing.DEFINITION_ID, BatteryDots.DEFINITION_ID).forEach { id ->
            val battery = checkNotNull(bundled.get(id))
            assertEquals("battery", battery.category)
            assertEquals("power_events", battery.updatePolicy)
            assertEquals(emptyList<String>(), battery.capabilities)
        }
        assertEquals(listOf("4x1"), bundled.get(BatteryDots.DEFINITION_ID)?.supportedSizes)
        val shortcut = checkNotNull(bundled.get(AppShortcut.DEFINITION_ID))
        assertEquals("app", shortcut.category)
        assertEquals("user_action", shortcut.updatePolicy)
        assertEquals(listOf("1x1"), shortcut.supportedSizes)
        listOf(WeatherNow.DEFINITION_ID, WeatherForecast.DEFINITION_ID).forEach { id ->
            val weather = checkNotNull(bundled.get(id))
            assertEquals("weather", weather.category)
            assertEquals("weather_worker", weather.updatePolicy)
            assertEquals(emptyList<String>(), weather.capabilities) // city weather needs none
        }
        assertEquals(listOf("2x2"), bundled.get(WeatherNow.DEFINITION_ID)?.supportedSizes)
        assertEquals(listOf("4x2"), bundled.get(WeatherForecast.DEFINITION_ID)?.supportedSizes)
        assertEquals(listOf("clock", "calendar", "battery", "weather", "app"), bundled.categories())
    }

    @Test
    fun everyBundledDefinitionHasAPinTarget() {
        bundled.all().forEach {
            val target = checkNotNull(WidgetProviders.forDefinition(it.id)) { it.id }
            assertEquals(it.id, it.providerKey, target.key)
            assertTrue(it.id, it.supportedSizes.contains(target.sizeClass))
        }
    }

    @Test
    fun bundledUpdatePoliciesAreKnown() {
        val known = setOf(
            "system_driven",
            "midnight_worker",
            "power_events",
            "weather_worker",
            "user_action"
        )
        bundled.all().forEach { assertTrue(it.id, it.updatePolicy in known) }
    }

    @Test
    fun queriesFilterInFileOrder() {
        val registry = WidgetDefinitionRegistry(
            listOf(
                definition("a"),
                definition("b", category = "battery", wave = "v1.0"),
                definition("c")
            )
        )
        assertEquals(listOf("a", "c"), registry.byCategory("clock").map { it.id })
        assertEquals(listOf("b"), registry.byWave("v1.0").map { it.id })
        assertEquals(listOf("clock", "battery"), registry.categories())
        assertNull(registry.get("missing"))
    }

    @Test
    fun duplicateOrBlankIdsAreRefused() {
        assertThrows(IllegalArgumentException::class.java) {
            WidgetDefinitionRegistry(listOf(definition("a"), definition("a")))
        }
        assertThrows(IllegalArgumentException::class.java) {
            WidgetDefinitionRegistry(listOf(definition(" ")))
        }
    }

    @Test
    fun unreadableFileThrows() {
        assertThrows(IllegalStateException::class.java) {
            WidgetDefinitionRegistry.parse("[{\"id\": 1}]")
        }
    }
}
