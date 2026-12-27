package com.widgets.widgetsapp.feature.home

import android.os.Looper
import com.widgets.widgetsapp.core.data.settings.ThemeMaterial
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import com.widgets.widgetsapp.core.fabric.color.Material
import com.widgets.widgetsapp.feature.common.CLOCK
import com.widgets.widgetsapp.feature.common.FakeLibraryRepository
import com.widgets.widgetsapp.feature.common.definition
import com.widgets.widgetsapp.feature.common.preset
import com.widgets.widgetsapp.feature.common.registryOf
import com.widgets.widgetsapp.feature.detail.FakeDetailBackend
import com.widgets.widgetsapp.feature.settings.FakeSettingsRepository
import com.widgets.widgetsapp.widgets.preview.PreviewFrame
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeViewModelTest {
    private val settings = FakeSettingsRepository()
    private val library = FakeLibraryRepository()
    private val backend = FakeDetailBackend()
    private val later = definition("clock-dg5", wave = "v1.0")
    private val viewModel =
        HomeViewModel(settings, registryOf(CLOCK, later), library, backend) { LocalTime.NOON }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun featuresTheCurrentWaveOnly() {
        assertEquals(listOf(CLOCK), viewModel.featured)
    }

    @Test
    fun presetsAndFavouritesFollowTheLibrary(): Unit = runBlocking {
        idle()
        assertEquals(emptyList<Any>(), viewModel.presets.value)
        library.presets.value = listOf(preset(1))
        viewModel.toggleFavourite(CLOCK.id)
        idle()
        assertEquals(listOf(1L), viewModel.presets.value?.map { it.id })
        assertEquals(setOf(CLOCK.id), viewModel.favourites.value)
        viewModel.toggleFavourite(CLOCK.id)
        idle()
        assertTrue(viewModel.favourites.value.isEmpty())
    }

    @Test
    fun previewsBakeInTheThemeMaterialOnceTheFrameIsKnown(): Unit = runBlocking {
        idle()
        assertTrue(viewModel.previews.value.isEmpty())
        viewModel.setFrame(PreviewFrame(96f, 2f, 320, night = false))
        idle()
        assertEquals(setOf(CLOCK.id), viewModel.previews.value.keys)
        val linen = FabricPresets.forMaterial(Material.LINEN).first().key
        assertEquals(linen, backend.previews.last().preset)
        settings.setMaterial(ThemeMaterial.DENIM)
        idle()
        val denim = FabricPresets.forMaterial(Material.DENIM).first().key
        assertEquals(denim, backend.previews.last().preset)
        assertEquals(ThemeMaterial.DENIM, viewModel.settings.value.material)
    }
}
