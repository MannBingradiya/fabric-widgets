package com.widgets.widgetsapp.feature.detail

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.widgets.widgetsapp.core.fabric.color.Material
import com.widgets.widgetsapp.core.fabric.engine.StitchStyle
import com.widgets.widgetsapp.widgets.pin.PinResult
import com.widgets.widgetsapp.widgets.preview.PreviewFrame
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

/** One-off results shown under the buttons. */
enum class DetailNotice { PIN_REQUESTED, PIN_UNSUPPORTED, PIN_REFUSED, SAVE_LOCKED }

/**
 * Detail/Customise for `clock-an0` (04 §2). The preview bakes again on every change; a newer
 * change cancels a bake in progress, so only one runs. While nothing changes it redraws every
 * [REFRESH_MS] so the hands follow the clock.
 */
@HiltViewModel
class DetailViewModel(private val backend: DetailBackend, private val clock: () -> LocalTime) :
    ViewModel() {
    @Inject
    constructor(backend: DetailBackend) : this(backend, LocalTime::now)

    private val _state = MutableStateFlow(CustomiseState())
    val state: StateFlow<CustomiseState> = _state.asStateFlow()

    private val frame = MutableStateFlow<PreviewFrame?>(null)

    private val _preview = MutableStateFlow<Bitmap?>(null)
    val preview: StateFlow<Bitmap?> = _preview.asStateFlow()

    private val _baking = MutableStateFlow(false)
    val baking: StateFlow<Boolean> = _baking.asStateFlow()

    private val _notice = MutableStateFlow<DetailNotice?>(null)
    val notice: StateFlow<DetailNotice?> = _notice.asStateFlow()

    init {
        viewModelScope.launch { previews() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun previews() {
        combine(_state, frame.filterNotNull()) { s, f -> s to f }.collectLatest { (s, f) ->
            while (true) {
                _baking.value = true
                _preview.value = backend.preview(s.toChoice(), f, clock())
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

    /** Save preset is Pro (03 §6); until the paywall (M1) it only explains that. */
    fun savePreset() {
        Timber.d("detail save preset: locked (Pro)")
        _notice.value = DetailNotice.SAVE_LOCKED
    }

    fun addToHome() {
        val choice = _state.value.toChoice()
        Timber.i("detail add to home %s", choice.preset)
        viewModelScope.launch {
            _notice.value = when (backend.pin(choice)) {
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
    }
}
