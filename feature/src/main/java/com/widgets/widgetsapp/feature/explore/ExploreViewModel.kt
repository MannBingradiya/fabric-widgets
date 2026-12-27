package com.widgets.widgetsapp.feature.explore

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.widgets.widgetsapp.core.data.library.LibraryRepository
import com.widgets.widgetsapp.core.data.settings.SettingsRepository
import com.widgets.widgetsapp.feature.common.CardPreviews
import com.widgets.widgetsapp.feature.common.toFabric
import com.widgets.widgetsapp.feature.detail.DetailBackend
import com.widgets.widgetsapp.widgets.preview.PreviewFrame
import com.widgets.widgetsapp.widgets.registry.DefinitionTier
import com.widgets.widgetsapp.widgets.registry.WidgetDefinition
import com.widgets.widgetsapp.widgets.registry.WidgetDefinitionRegistry
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

/** The Free/Pro filter (04 §2). */
enum class TierFilter { ALL, FREE, PRO }

/** What Explore is filtered by. A null [category] means all categories. */
data class ExploreQuery(
    val text: String = "",
    val category: String? = null,
    val tier: TierFilter = TierFilter.ALL
) {
    /** Name or category contains [text], ignoring case; then category and tier. */
    fun apply(all: List<WidgetDefinition>): List<WidgetDefinition> =
        all.filter { matchesText(it) && matchesCategory(it) && matchesTier(it) }

    private fun matchesCategory(d: WidgetDefinition): Boolean =
        category == null || d.category == category

    private fun matchesText(d: WidgetDefinition): Boolean {
        val needle = text.trim()
        return needle.isEmpty() ||
            d.name.contains(needle, ignoreCase = true) ||
            d.category.contains(needle, ignoreCase = true)
    }

    private fun matchesTier(d: WidgetDefinition): Boolean = when (tier) {
        TierFilter.ALL -> true
        TierFilter.FREE -> d.tier == DefinitionTier.FREE
        TierFilter.PRO -> d.tier == DefinitionTier.PRO
    }
}

/** Explore (04 §2): browse the registry by category, filter free/pro, search by name. */
@HiltViewModel
class ExploreViewModel(
    private val registry: WidgetDefinitionRegistry,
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

    val categories: List<String> = registry.categories()

    private val _query = MutableStateFlow(ExploreQuery())
    val query: StateFlow<ExploreQuery> = _query.asStateFlow()

    val results: StateFlow<List<WidgetDefinition>> = _query.map { it.apply(registry.all()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, registry.all())

    val favourites: StateFlow<Set<String>> = library.favouriteWidgets.map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val previews: StateFlow<Map<String, Bitmap>> = cards.previews(
        flowOf(registry.all().map { it.id }),
        settingsRepository.settings.map { it.material.toFabric() }
    ).stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun setFrame(frame: PreviewFrame) = cards.setFrame(frame)

    /** Search text is user input: only its length is logged. */
    fun setText(text: String) {
        Timber.v("explore search length=%d", text.length)
        _query.update { it.copy(text = text) }
    }

    fun setCategory(category: String?) {
        Timber.d("explore category %s", category ?: "all")
        _query.update { it.copy(category = category) }
    }

    fun setTier(tier: TierFilter) {
        Timber.d("explore tier %s", tier)
        _query.update { it.copy(tier = tier) }
    }

    fun toggleFavourite(definitionId: String) {
        val next = definitionId !in favourites.value
        Timber.d("explore favourite %s=%b", definitionId, next)
        viewModelScope.launch { library.setFavourite(definitionId, next) }
    }
}
