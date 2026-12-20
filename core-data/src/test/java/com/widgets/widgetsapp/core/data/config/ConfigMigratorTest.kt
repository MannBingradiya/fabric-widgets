package com.widgets.widgetsapp.core.data.config

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigMigratorTest {
    private val migrator = ConfigMigrator(ConfigJson.default)

    @Test
    fun unknownKeysAreIgnored() {
        val config = migrator.upgrade("""{"widgetId":"clock-an0","future":42}""", 1)
        assertEquals("clock-an0", config.widgetId)
    }

    @Test
    fun missingOptionalFieldsGetDefaults() {
        val config = migrator.upgrade("""{"widgetId":"clock-an0"}""", 1)
        assertEquals(WidgetConfig.CURRENT_CONFIG_VERSION, config.schemaVersion)
        assertTrue(config.fabric.isEmpty())
        assertTrue(config.options.isEmpty())
    }

    @Test
    fun outOfRangeFabricValuesAreClamped() {
        val raw = """{"widgetId":"w","fabric":""" +
            """{"textureIntensity":1.7,"weaveScale":0.1,"zoom":1.0,"preset":"ivory"}}"""
        val fabric = migrator.upgrade(raw, 1).fabric
        assertEquals(1.0, fabric.getValue("textureIntensity").jsonPrimitive.double, 0.0)
        assertEquals(0.4, fabric.getValue("weaveScale").jsonPrimitive.double, 0.0)
        assertEquals(1.0, fabric.getValue("zoom").jsonPrimitive.double, 0.0)
        assertEquals(JsonPrimitive("ivory"), fabric["preset"])
    }

    @Test
    fun nonNumericRangeKeyIsLeftAlone() {
        val fabric = migrator.upgrade("""{"widgetId":"w","fabric":{"zoom":"big"}}""", 1).fabric
        assertEquals(JsonPrimitive("big"), fabric["zoom"])
    }

    @Test
    fun newerStoredVersionStillDecodes() {
        val config = migrator.upgrade("""{"schemaVersion":5,"widgetId":"w","newKey":true}""", 5)
        assertEquals(WidgetConfig.CURRENT_CONFIG_VERSION, config.schemaVersion)
    }

    @Test
    fun missingMigrationStepFails() {
        assertThrows(IllegalStateException::class.java) {
            migrator.upgrade("""{"widgetId":"w"}""", 0)
        }
    }
}
