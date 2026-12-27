package com.widgets.widgetsapp.feature.favourites

import android.os.Looper
import com.widgets.widgetsapp.feature.common.CLOCK
import com.widgets.widgetsapp.feature.common.FakeLibraryRepository
import com.widgets.widgetsapp.feature.common.preset
import com.widgets.widgetsapp.feature.common.registryOf
import com.widgets.widgetsapp.feature.detail.FakeDetailBackend
import com.widgets.widgetsapp.feature.settings.FakeSettingsRepository
import com.widgets.widgetsapp.widgets.preview.PreviewFrame
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FavouritesViewModelTest {
    private val library = FakeLibraryRepository()
    private val backend = FakeDetailBackend()
    private val viewModel = FavouritesViewModel(
        registryOf(CLOCK),
        library,
        FakeSettingsRepository(),
        backend
    ) { LocalTime.NOON }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun emptyLibraryIsEmpty() {
        idle()
        assertTrue(checkNotNull(viewModel.saved.value).isEmpty)
    }

    @Test
    fun showsKnownFavouritesAndPresets() {
        library.favouriteWidgets.value = listOf("gone-0", CLOCK.id)
        library.presets.value = listOf(preset(2), preset(1))
        idle()
        val saved = checkNotNull(viewModel.saved.value)
        assertEquals(listOf(CLOCK), saved.widgets)
        assertEquals(listOf(2L, 1L), saved.presets.map { it.id })
        assertFalse(saved.isEmpty)
    }

    @Test
    fun removeAndDeleteChangeTheLibrary() {
        library.favouriteWidgets.value = listOf(CLOCK.id)
        library.presets.value = listOf(preset(1))
        viewModel.removeFavourite(CLOCK.id)
        viewModel.deletePreset(1)
        idle()
        assertTrue(checkNotNull(viewModel.saved.value).isEmpty)
    }

    @Test
    fun onlyFavouritesGetPreviews() {
        viewModel.setFrame(PreviewFrame(96f, 2f, 320, night = false))
        idle()
        assertTrue(viewModel.previews.value.isEmpty())
        library.favouriteWidgets.value = listOf(CLOCK.id)
        idle()
        assertEquals(setOf(CLOCK.id), viewModel.previews.value.keys)
    }
}
