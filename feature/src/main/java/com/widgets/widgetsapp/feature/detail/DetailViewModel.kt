package com.widgets.widgetsapp.feature.detail

import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.widgets.widgetsapp.core.data.library.LibraryRepository
import com.widgets.widgetsapp.core.fabric.color.Material
import com.widgets.widgetsapp.core.fabric.engine.StitchStyle
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.pin.PinResult
import com.widgets.widgetsapp.widgets.preview.PreviewFrame
import com.widgets.widgetsapp.widgets.registry.WidgetDefinition
import com.widgets.widgetsapp.widgets.registry.WidgetDefinitionRegistry
import com.widgets.widgetsapp.widgets.shortcut.AppShortcut
import com.widgets.widgetsapp.widgets.shortcut.LauncherApp
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

/** One-off results shown under the buttons. */
enum class DetailNotice { PIN_REQUESTED, PIN_UNSUPPORTED, PIN_REFUSED, SAVE_LOCKED, APP_NEEDED }

/**
 * Detail/Customise (04 §2) for the definition in the route ([ARG_DEFINITION]), seeded from a saved
 * preset when [ARG_PRESET] names one. [definition] is null for an id the registry does not know;
 * then nothing bakes. The preview bakes again on every change; a newer change cancels a bake in
 * progress, so only one runs. While nothing changes it redraws every [REFRESH_MS] so the hands
 * follow the clock.
 */
@Suppress("TooManyFunctions") // One function per screen control, as in the prototype.
@HiltViewModel
class DetailViewModel(
    private val backend: DetailBackend,
    private val library: LibraryRepository,
    registry: WidgetDefinitionRegistry,
    savedState: SavedStateHandle,
    private val clock: () -> LocalTime
) : ViewModel() {
    @Inject
    constructor(
        backend: DetailBackend,
        library: LibraryRepository,
        registry: WidgetDefinitionRegistry,
        savedState: SavedStateHandle
    ) : this(backend, library, registry, savedState, LocalTime::now)

    val definition: WidgetDefinition? = savedState.get<String>(ARG_DEFINITION)?.let(registry::get)

    val favourite: StateFlow<Boolean> = library.favouriteWidgets
        .map { ids -> definition?.id in ids }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _state = MutableStateFlow(CustomiseState())
    val state: StateFlow<CustomiseState> = _state.asStateFlow()

    private val frame = MutableStateFlow<PreviewFrame?>(null)

    private val _preview = MutableStateFlow<Bitmap?>(null)
    val preview: StateFlow<Bitmap?> = _preview.asStateFlow()

    private val _baking = MutableStateFlow(false)
    val baking: StateFlow<Boolean> = _baking.asStateFlow()

    /** True for `app_shortcut`: the screen shows the app row. */
    val needsApp: Boolean = definition?.id == AppShortcut.DEFINITION_ID

    private val _app = MutableStateFlow<LauncherApp?>(null)

    /** The chosen app of an `app_shortcut`, or null. */
    val app: StateFlow<LauncherApp?> = _app.asStateFlow()

    private val _notice = MutableStateFlow<DetailNotice?>(null)
    val notice: StateFlow<DetailNotice?> = _notice.asStateFlow()

    init {
        val presetId = savedState.get<Long>(ARG_PRESET) ?: NO_PRESET
        if (definition == null) {
            Timber.w("detail: unknown definition %s", savedState.get<String>(ARG_DEFINITION))
        } else {
            Timber.i("detail %s preset=%b", definition.id, presetId != NO_PRESET)
            if (presetId != NO_PRESET) viewModelScope.launch { loadPreset(presetId) }
            viewModelScope.launch { previews() }
        }
    }

    private suspend fun loadPreset(id: Long) {
        val preset = library.preset(id)
        if (preset == null) {
            Timber.w("detail: preset id=%d gone, defaults kept", id)
        } else {
            _state.value = CustomiseState.from(FabricChoice.decode(preset.fabricJson))
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun previews() {
        val id = checkNotNull(definition).id
        combine(_state, frame.filterNotNull(), _app) { s, f, a -> Triple(s, f, a) }
            .collectLatest { (s, f, a) ->
                while (true) {
                    _baking.value = true
                    _preview.value = backend.preview(id, s.toChoice(), f, clock(), a?.app)
                    _baking.value = false
                    delay(REFRESH_MS)
                }
            }
    }

    /** The preview's size and theme, from the screen. */
    fun setFrame(next: PreviewFrame) {
        Timber.v("detail frame %.0fdp night=%b", next.sizeDp, next.night)
        frame.value = next
    }

    fun setMaterial(material: Material) = change("material %s", material) {
        it.withMaterial(material)
    }

    fun setPreset(key: String) = change("preset %s", key) { it.withPreset(key) }

    fun setAppearance(appearance: String) = change("appearance %s", appearance) {
        it.withAppearance(appearance)
    }

    fun setStitch(stitch: StitchStyle) = change("stitch %s", stitch) { it.withStitch(stitch) }

    fun step(knob: FabricKnob, up: Boolean) = change("step %s", "$knob ${if (up) "+" else "-"}") {
        it.step(knob, up)
    }

    fun reset() = change("reset %s", "knobs") { it.resetKnobs() }

    /** The app for an `app_shortcut` (its name is not logged). */
    fun setApp(app: LauncherApp) {
        Timber.d("detail app chosen")
        _notice.value = null
        _app.value = app
    }

    fun toggleFavourite() {
        val id = definition?.id ?: return
        val next = !favourite.value
        Timber.d("detail favourite %s=%b", id, next)
        viewModelScope.launch { library.setFavourite(id, next) }
    }

    /** Save preset is Pro (03 §6); until the paywall (M1) it only explains that. */
    fun savePreset() {
        Timber.d("detail save preset: locked (Pro)")
        _notice.value = DetailNotice.SAVE_LOCKED
    }

    fun addToHome() {
        val id = definition?.id ?: return
        val choice = _state.value.toChoice()
        val app = _app.value?.app
        if (needsApp && app == null) {
            Timber.d("detail add to home %s: no app chosen", id)
            _notice.value = DetailNotice.APP_NEEDED
            return
        }
        Timber.i("detail add to home %s %s", id, choice.preset)
        viewModelScope.launch {
            _notice.value = when (backend.pin(id, choice, app)) {
                PinResult.REQUESTED -> DetailNotice.PIN_REQUESTED
                PinResult.UNSUPPORTED -> DetailNotice.PIN_UNSUPPORTED
                PinResult.REFUSED -> DetailNotice.PIN_REFUSED
            }
        }
    }

    private fun change(format: String, arg: Any, block: (CustomiseState) -> CustomiseState) {
        Timber.d("detail $format", arg)
        _notice.value = null
        _state.update(block)
    }

    companion object {
        /** The hands follow the clock; once every 30 s is enough for a minute hand. */
        const val REFRESH_MS = 30_000L

        /** Route argument: the definition id. */
        const val ARG_DEFINITION = "definitionId"

        /** Route argument: a saved preset id, or [NO_PRESET]. */
        const val ARG_PRESET = "preset"
        const val NO_PRESET = -1L
    }
}
