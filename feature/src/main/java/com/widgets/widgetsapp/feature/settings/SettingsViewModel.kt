package com.widgets.widgetsapp.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.AppearanceMode
import com.widgets.widgetsapp.core.data.settings.SettingsRepository
import com.widgets.widgetsapp.core.data.settings.TemperatureUnit
import com.widgets.widgetsapp.core.data.settings.ThemeMaterial
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

/** One-off results shown under the controls. */
enum class SettingsNotice { CITY_SAVED, CACHE_CLEARED }

/** Settings (04 §2): theme, units, default city, cache clear. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val renderer: FabricRenderer
) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        repository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _notice = MutableStateFlow<SettingsNotice?>(null)
    val notice: StateFlow<SettingsNotice?> = _notice.asStateFlow()

    fun setMaterial(material: ThemeMaterial) = save("material") { repository.setMaterial(material) }

    fun setAppearance(appearance: AppearanceMode) =
        save("appearance") { repository.setAppearance(appearance) }

    fun setUnit(unit: TemperatureUnit) = save("unit") { repository.setUnit(unit) }

    fun setDefaultCity(city: String) = save("city") {
        repository.setDefaultCity(city)
        _notice.value = SettingsNotice.CITY_SAVED
    }

    /** Drops the cached fabric bakes; widgets bake again on their next update. */
    fun clearCache() {
        Timber.i("settings: clear bake cache")
        renderer.clear()
        _notice.value = SettingsNotice.CACHE_CLEARED
    }

    private fun save(what: String, block: suspend () -> Unit) {
        Timber.v("settings save %s", what)
        viewModelScope.launch {
            try {
                block()
            } catch (e: IOException) {
                Timber.e(e, "settings save %s failed", what)
            }
        }
    }
}
