package com.widgets.widgetsapp.feature.detail

import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import com.widgets.widgetsapp.core.data.billing.ProState
import com.widgets.widgetsapp.core.fabric.color.Material
import com.widgets.widgetsapp.core.fabric.engine.StitchStyle
import com.widgets.widgetsapp.feature.common.CLOCK
import com.widgets.widgetsapp.feature.common.FakeLibraryRepository
import com.widgets.widgetsapp.feature.common.SHORTCUT
import com.widgets.widgetsapp.feature.common.preset
import com.widgets.widgetsapp.feature.common.registryOf
import com.widgets.widgetsapp.feature.common.testUnlock
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.pin.PinResult
import com.widgets.widgetsapp.widgets.preview.PreviewFrame
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutOptions
import com.widgets.widgetsapp.widgets.shortcut.LauncherApp
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DetailViewModelTest {
    private val backend = FakeDetailBackend()
    private val library = FakeLibraryRepository()
    private val unlock = testUnlock()
    private val viewModel = detail()

    private fun detail(id: String = CLOCK.id, preset: Long? = null): DetailViewModel {
        val args = mutableMapOf<String, Any>(DetailViewModel.ARG_DEFINITION to id)
        preset?.let { args[DetailViewModel.ARG_PRESET] = it }
        return DetailViewModel(
            backend,
            library,
            registryOf(CLOCK, SHORTCUT),
            SavedStateHandle(args),
            unlock
        ) {
            LocalTime.NOON
        }
    }
    private val frame = PreviewFrame(180f, 2f, 320, night = false)

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun noPreviewBeforeTheFrameIsKnown() {
        idle()
        assertTrue(backend.previews.isEmpty())
        assertNull(viewModel.preview.value)
    }

    @Test
    fun everyChangeBakesThePreviewAgain() {
        viewModel.setFrame(frame)
        idle()
        assertEquals(1, backend.previews.size)
        assertEquals(listOf(CLOCK.id), backend.previewIds)
        assertNotNull(viewModel.preview.value)
        assertFalse(viewModel.baking.value)
        viewModel.step(FabricKnob.ZOOM, up = true)
        viewModel.setStitch(StitchStyle.TOPSTITCH)
        idle()
        val last = backend.previews.last()
        assertEquals(1.15f, last.zoom, 0f)
        assertEquals("TOPSTITCH", last.stitch)
    }

    @Test
    fun picksUpdateTheState() {
        viewModel.setMaterial(Material.DENIM)
        viewModel.setAppearance("LIGHT")
        val preset = viewModel.state.value.presets[1].key
        viewModel.setPreset(preset)
        viewModel.step(FabricKnob.SHADE, up = true)
        val s = viewModel.state.value
        assertEquals(Material.DENIM, s.material)
        assertEquals("LIGHT", s.appearance)
        assertEquals(preset, s.presetKey)
        assertEquals(5f, s.value(FabricKnob.SHADE), 0f)
        viewModel.reset()
        assertTrue(viewModel.state.value.isDefault)
    }

    @Test
    fun addToHomeSendsTheChoiceAndShowsTheResult() {
        viewModel.step(FabricKnob.SHADE, up = false)
        viewModel.addToHome()
        idle()
        assertEquals(-5, backend.pins.single().shade)
        assertEquals(listOf(CLOCK.id), backend.pinIds)
        assertEquals(DetailNotice.PIN_REQUESTED, viewModel.notice.value)
        backend.pinResult = PinResult.UNSUPPORTED
        viewModel.addToHome()
        idle()
        assertEquals(DetailNotice.PIN_UNSUPPORTED, viewModel.notice.value)
        backend.pinResult = PinResult.REFUSED
        viewModel.addToHome()
        idle()
        assertEquals(DetailNotice.PIN_REFUSED, viewModel.notice.value)
    }

    @Test
    fun freeUsersMeetThePaywallForProPresetsAndSaving() {
        viewModel.savePreset()
        assertTrue(viewModel.paywall.value)
        viewModel.paywallShown()
        assertFalse(viewModel.paywall.value)
        viewModel.setPreset("ivory") // free: placing goes ahead
        viewModel.addToHome()
        idle()
        assertFalse(viewModel.paywall.value)
        assertEquals(DetailNotice.PIN_REQUESTED, viewModel.notice.value)
        viewModel.setPreset("pearl") // Pro: try in the preview, the Paywall on placing
        assertEquals("pearl", viewModel.state.value.presetKey)
        viewModel.addToHome()
        assertTrue(viewModel.paywall.value)
        assertEquals(1, backend.pins.size)
    }

    @Test
    fun proPlacesAnyPresetAndSavesWithAName() {
        runBlocking { unlock.buy() }
        idle()
        assertEquals(ProState.PRO, viewModel.pro.value)
        viewModel.setPreset("pearl")
        viewModel.addToHome()
        idle()
        assertEquals(1, backend.pins.size)
        viewModel.savePreset()
        assertTrue(viewModel.naming.value)
        viewModel.cancelSave()
        assertFalse(viewModel.naming.value)
        viewModel.savePreset()
        viewModel.confirmSave("  ", "My Pearl")
        idle()
        assertEquals(DetailNotice.PRESET_SAVED, viewModel.notice.value)
        val saved = library.presets.value.single()
        assertEquals("My Pearl", saved.name)
        assertEquals("LINEN", saved.material)
        assertEquals("pearl", FabricChoice.decode(saved.fabricJson).preset)
        viewModel.step(FabricKnob.WEAVE, up = true)
        assertNull(viewModel.notice.value)
    }

    @Test
    fun savedPresetSeedsTheState() {
        val choice = FabricChoice(preset = "indigo", appearance = "DARK", shade = 10, zoom = 1.3f)
        library.presets.value = listOf(preset(7, choice = choice))
        val seeded = detail(preset = 7)
        seeded.setFrame(frame)
        idle()
        val s = seeded.state.value
        assertEquals(Material.DENIM, s.material)
        assertEquals("indigo", s.presetKey)
        assertEquals("DARK", s.appearance)
        assertEquals(1.3f, s.value(FabricKnob.ZOOM), 0f)
        assertEquals(10, backend.previews.last().shade)
    }

    @Test
    fun missingPresetKeepsTheDefaults() {
        val seeded = detail(preset = 99)
        idle()
        assertEquals(CustomiseState(), seeded.state.value)
    }

    @Test
    fun unknownDefinitionBakesNothing() {
        val missing = detail(id = "gone-0")
        missing.setFrame(frame)
        missing.toggleFavourite()
        idle()
        assertNull(missing.definition)
        missing.addToHome()
        idle()
        assertTrue(backend.previews.isEmpty())
        assertTrue(backend.pins.isEmpty())
        assertTrue(library.favouriteWidgets.value.isEmpty())
    }

    @Test
    fun favouriteToggles() {
        idle()
        assertFalse(viewModel.favourite.value)
        viewModel.toggleFavourite()
        idle()
        assertTrue(viewModel.favourite.value)
        assertEquals(listOf(CLOCK.id), library.favouriteWidgets.value)
        viewModel.toggleFavourite()
        idle()
        assertFalse(viewModel.favourite.value)
    }

    @Test
    fun appShortcutNeedsAnAppBeforeItIsPinned() {
        assertFalse(viewModel.needsApp)
        val shortcut = detail(SHORTCUT.id)
        assertTrue(shortcut.needsApp)
        shortcut.setFrame(frame)
        shortcut.addToHome()
        idle()
        assertEquals(DetailNotice.APP_NEEDED, shortcut.notice.value)
        assertTrue(backend.pinIds.isEmpty())

        val notes = LauncherApp("Notes", AppShortcutOptions("com.example.notes", "a.Main"))
        shortcut.setApp(notes)
        idle()
        assertNull(shortcut.notice.value)
        assertEquals(notes, shortcut.app.value)
        assertEquals(notes.app, backend.previewApps.last())
        shortcut.addToHome()
        idle()
        assertEquals(listOf<AppShortcutOptions?>(notes.app), backend.pinApps)
        assertEquals(DetailNotice.PIN_REQUESTED, shortcut.notice.value)
    }
}
