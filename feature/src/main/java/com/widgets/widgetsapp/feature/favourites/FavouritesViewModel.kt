package com.widgets.widgetsapp.feature.favourites

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.widgets.widgetsapp.core.data.library.LibraryRepository
import com.widgets.widgetsapp.core.data.library.SavedPreset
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

/** Favourite widgets (newest first) and saved presets. */
data class Saved(val widgets: List<WidgetDefinition>, val presets: List<SavedPreset>) {
    val isEmpty: Boolean get() = widgets.isEmpty() && presets.isEmpty()
}

/**
 * Favourites (04 §2): favourite widgets from `favorite` and saved presets from `user_preset`.
 * [saved] is null while loading. A favourite whose definition is gone from the registry is skipped.
 */
@HiltViewModel
class FavouritesViewModel(
    registry: WidgetDefinitionRegistry,
    private val library: LibraryRepository,
    settingsRepository: SettingsRepository,
    backend: DetailBackend,
    clock: () -> LocalTime
) : ViewModel() {
    @Inject
    constructor(
        registry: WidgetDefinitionRegistry,
        library: LibraryRepository,
        settingsRepository: SettingsRepository,
        backend: DetailBackend
    ) : this(registry, library, settingsRepository, backend, LocalTime::now)

    private val cards = CardPreviews(backend, clock)

    private val widgets = library.favouriteWidgets.map { ids ->
        val found = ids.mapNotNull { registry.get(it) }
        val unknown = ids.size - found.size
        if (unknown > 0) Timber.w("favourites: %d unknown ids skipped", unknown)
        found
    }

    val saved: StateFlow<Saved?> = combine(widgets, library.presets) { w, p -> Saved(w, p) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val previews: StateFlow<Map<String, Bitmap>> = cards.previews(
        widgets.map { list -> list.map { it.id } },
        settingsRepository.settings.map { it.material.toFabric() }
    ).stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun setFrame(frame: PreviewFrame) = cards.setFrame(frame)

    /** The heart on a favourite card removes it. */
    fun removeFavourite(definitionId: String) {
        Timber.d("favourites remove %s", definitionId)
        viewModelScope.launch { library.setFavourite(definitionId, false) }
    }

    fun deletePreset(id: Long) {
        Timber.d("favourites delete preset id=%d", id)
        viewModelScope.launch { library.deletePreset(id) }
    }
}
