package com.widgets.widgetsapp.feature.home

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.widgets.widgetsapp.core.data.library.LibraryRepository
import com.widgets.widgetsapp.core.data.library.SavedPreset
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.SettingsRepository
import com.widgets.widgetsapp.feature.common.CardPreviews
import com.widgets.widgetsapp.feature.common.toFabric
import com.widgets.widgetsapp.feature.detail.DetailBackend
import com.widgets.widgetsapp.widgets.preview.PreviewFrame
import com.widgets.widgetsapp.widgets.registry.WidgetDefinition
import com.widgets.widgetsapp.widgets.registry.WidgetDefinitionRegistry
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Home (04 §2): the app theme from Settings, featured widgets (the registry's [FEATURED_WAVE]) and
 * saved presets. [presets] is null while loading.
 */
@HiltViewModel
class HomeViewModel(
    settingsRepository: SettingsRepository,
    registry: WidgetDefinitionRegistry,
    private val library: LibraryRepository,
    backend: DetailBackend,
    clock: () -> LocalTime
) : ViewModel() {
    @Inject
    constructor(
        settingsRepository: SettingsRepository,
        registry: WidgetDefinitionRegistry,
        library: LibraryRepository,
        backend: DetailBackend
    ) : this(settingsRepository, registry, library, backend, LocalTime::now)

    private val cards = CardPreviews(backend, clock)

    val featured: List<WidgetDefinition> = registry.byWave(FEATURED_WAVE)

    val settings: StateFlow<AppSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val presets: StateFlow<List<SavedPreset>?> =
        library.presets.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val favourites: StateFlow<Set<String>> = library.favouriteWidgets.map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val previews: StateFlow<Map<String, Bitmap>> =
        cards.previews(flowOf(featured.map { it.id }), settings.map { it.material.toFabric() })
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun setFrame(frame: PreviewFrame) = cards.setFrame(frame)

    fun toggleFavourite(definitionId: String) {
        val next = definitionId !in favourites.value
        Timber.d("home favourite %s=%b", definitionId, next)
        viewModelScope.launch { library.setFavourite(definitionId, next) }
    }

    companion object {
        /** The release whose definitions Home features. */
        const val FEATURED_WAVE = "v0.9"
    }
}
