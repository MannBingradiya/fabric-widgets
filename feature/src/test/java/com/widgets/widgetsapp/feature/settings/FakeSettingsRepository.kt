package com.widgets.widgetsapp.feature.settings

import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.AppearanceMode
import com.widgets.widgetsapp.core.data.settings.SettingsRepository
import com.widgets.widgetsapp.core.data.settings.TemperatureUnit
import com.widgets.widgetsapp.core.data.settings.ThemeMaterial
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** In-memory [SettingsRepository]; [failWrites] makes every write throw like a full disk. */
class FakeSettingsRepository(var failWrites: Boolean = false) : SettingsRepository {
    override val settings = MutableStateFlow(AppSettings())

    override suspend fun setMaterial(material: ThemeMaterial) = change {
        it.copy(material = material)
    }

    override suspend fun setAppearance(appearance: AppearanceMode) =
        change { it.copy(appearance = appearance) }

    override suspend fun setUnit(unit: TemperatureUnit) = change { it.copy(unit = unit) }

    override suspend fun setDefaultCity(city: String) = change {
        it.copy(defaultCity = city.trim())
    }

    private fun change(block: (AppSettings) -> AppSettings) {
        if (failWrites) throw IOException("disk full")
        settings.update(block)
    }
}
