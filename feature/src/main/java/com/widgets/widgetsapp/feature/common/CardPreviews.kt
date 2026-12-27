package com.widgets.widgetsapp.feature.common

import android.graphics.Bitmap
import com.widgets.widgetsapp.core.data.settings.ThemeMaterial
import com.widgets.widgetsapp.core.fabric.color.Material
import com.widgets.widgetsapp.feature.detail.CustomiseState
import com.widgets.widgetsapp.feature.detail.DetailBackend
import com.widgets.widgetsapp.widgets.preview.PreviewFrame
import java.time.LocalTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.transformLatest
import timber.log.Timber

/** Side of a card preview in dp. */
const val CARD_PREVIEW_DP = 96f

/** The app theme's material (Settings) as a fabric material. */
fun ThemeMaterial.toFabric(): Material = when (this) {
    ThemeMaterial.LINEN -> Material.LINEN
    ThemeMaterial.DENIM -> Material.DENIM
}

/**
 * Small baked previews for definition cards (Home, Explore, Favourites), in the first preset of the
 * material picked in Settings. They bake once per change and do not follow the clock. Only
 * `clock-an0` has a renderer, so every card bakes through it until more definitions exist.
 */
class CardPreviews(private val backend: DetailBackend, private val clock: () -> LocalTime) {
    private val frame = MutableStateFlow<PreviewFrame?>(null)

    /** The card size and theme, from the screen. */
    fun setFrame(next: PreviewFrame) {
        frame.value = next
    }

    /** Previews by definition id; the map grows as each card finishes. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun previews(ids: Flow<List<String>>, material: Flow<Material>): Flow<Map<String, Bitmap>> =
        combine(
            ids.distinctUntilChanged(),
            material.distinctUntilChanged(),
            frame.filterNotNull()
        ) { i, m, f -> Triple(i, m, f) }.transformLatest { (i, m, f) ->
            val choice = CustomiseState().withMaterial(m).toChoice()
            val done = LinkedHashMap<String, Bitmap>()
            emit(emptyMap())
            i.forEach { id ->
                done[id] = backend.preview(choice, f, clock())
                emit(done.toMap())
            }
            Timber.d("card previews: %d baked in %s", done.size, m)
        }
}
