package com.widgets.widgetsapp.feature.detail

import android.os.Looper
import com.widgets.widgetsapp.core.fabric.color.Material
import com.widgets.widgetsapp.core.fabric.engine.StitchStyle
import com.widgets.widgetsapp.widgets.pin.PinResult
import com.widgets.widgetsapp.widgets.preview.PreviewFrame
import java.time.LocalTime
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
    private val viewModel = DetailViewModel(backend) { LocalTime.NOON }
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
    fun savePresetIsLockedAndAChangeClearsTheNotice() {
        viewModel.savePreset()
        assertEquals(DetailNotice.SAVE_LOCKED, viewModel.notice.value)
        viewModel.step(FabricKnob.WEAVE, up = true)
        assertNull(viewModel.notice.value)
    }
}
