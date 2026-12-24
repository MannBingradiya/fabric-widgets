package com.widgets.widgetsapp.core.data.settings

import kotlinx.coroutines.flow.Flow

/** App material (04 §2 Settings): picks the app's token set and the default fabric family. */
enum class ThemeMaterial { LINEN, DENIM }

/** App appearance; [SYSTEM] follows the phone's dark theme. */
enum class AppearanceMode { LIGHT, DARK, SYSTEM }

/** Temperature unit for weather widgets. */
enum class TemperatureUnit { CELSIUS, FAHRENHEIT }

/**
 * App settings kept in DataStore (01 §8: preferences are not in Room). [defaultCity] is user text:
 * never log it (docs/logging.md §5).
 */
data class AppSettings(
    val material: ThemeMaterial = ThemeMaterial.LINEN,
    val appearance: AppearanceMode = AppearanceMode.SYSTEM,
    val unit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val defaultCity: String = ""
)

/** Reads and writes [AppSettings]. */
interface SettingsRepository {
    /** Current settings; emits defaults when the store cannot be read. */
    val settings: Flow<AppSettings>

    suspend fun setMaterial(material: ThemeMaterial)

    suspend fun setAppearance(appearance: AppearanceMode)

    suspend fun setUnit(unit: TemperatureUnit)

    /** Stores the trimmed city; an empty value clears it. */
    suspend fun setDefaultCity(city: String)
}
