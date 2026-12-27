package com.widgets.widgetsapp.widgets.preview

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.format.DateFormat
import com.widgets.widgetsapp.core.fabric.engine.BakeResult
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.core.fabric.engine.PatchShape
import com.widgets.widgetsapp.widgets.clock.AnalogDial
import com.widgets.widgetsapp.widgets.clock.ClockBaker
import com.widgets.widgetsapp.widgets.clock.ClockBitmaps
import com.widgets.widgetsapp.widgets.clock.ClockDigital
import com.widgets.widgetsapp.widgets.clock.ClockFonts
import com.widgets.widgetsapp.widgets.clock.ClockGeometry
import com.widgets.widgetsapp.widgets.clock.ClockOval
import com.widgets.widgetsapp.widgets.clock.DigitalFace
import com.widgets.widgetsapp.widgets.clock.DigitalLayout
import com.widgets.widgetsapp.widgets.clock.DigitalPainter
import com.widgets.widgetsapp.widgets.clock.OvalLayout
import com.widgets.widgetsapp.widgets.clock.OvalPainter
import com.widgets.widgetsapp.widgets.clock.WaveBaker
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/** Where the preview is shown: its square side in dp, the screen density, and the dark theme. */
data class PreviewFrame(
    val sizeDp: Float,
    val density: Float,
    val densityDpi: Int,
    val night: Boolean
)

/**
 * The live preview of a clock definition as one bitmap (Detail screen and cards in `:feature`).
 * It bakes the cloth like the widget does, then draws the definition's face at [LocalTime] (an
 * analog dial and hands, a digital time, date and wave, or the oval clock as a 2:1 pill), in the
 * colours guarded against the baked pixels, so the preview matches the widget.
 */
class PreviewRenderer(
    private val renderer: FabricRenderer,
    private val context: Context,
    private val dispatcher: CoroutineDispatcher
) {
    @Inject
    constructor(renderer: FabricRenderer, @ApplicationContext context: Context) :
        this(renderer, context, Dispatchers.Default)

    suspend fun render(
        definitionId: String,
        choice: FabricChoice,
        frame: PreviewFrame,
        time: LocalTime
    ): Bitmap {
        val side = max(1, (frame.sizeDp * frame.density).roundToInt())
        if (definitionId == ClockOval.DEFINITION_ID) return oval(choice, frame, side, time)
        val spec = choice.toSpec(side, side, frame.density, PREVIEW_ID, frame.night)
        val baked = renderer.bake(spec)
        return withContext(dispatcher) {
            if (definitionId in ClockDigital.DEFINITION_IDS) {
                digital(definitionId, spec, baked, time)
            } else {
                analog(definitionId, choice, frame.densityDpi, spec, baked, time)
            }
        }
    }

    @Suppress("LongParameterList")
    private fun analog(
        definitionId: String,
        choice: FabricChoice,
        densityDpi: Int,
        spec: FabricSpec,
        baked: BakeResult,
        time: LocalTime
    ): Bitmap {
        val clock = ClockBaker.bake(
            ClockGeometry.sidePx(spec),
            densityDpi,
            baked.colors.ink,
            baked.colors.accent,
            AnalogDial.forDefinition(definitionId),
            ClockFonts.serif(context)
        )
        Timber.d(
            "preview %s %s %s %dpx at %s",
            definitionId,
            choice.preset,
            choice.appearance,
            spec.widthPx,
            time
        )
        return compose(baked.bitmap, clock, time)
    }

    /** The oval clock as a 2:1 pill: [side] wide, half as high. */
    private suspend fun oval(
        choice: FabricChoice,
        frame: PreviewFrame,
        side: Int,
        time: LocalTime
    ): Bitmap {
        val spec = choice.toSpec(
            side,
            max(1, side / 2),
            frame.density,
            PREVIEW_ID,
            frame.night,
            PatchShape.PILL
        )
        val baked = renderer.bake(spec)
        return withContext(dispatcher) {
            val layout = OvalLayout.of(spec)
            val at = LocalDate.now().atTime(time)
            val out = baked.bitmap.copy(Bitmap.Config.ARGB_8888, true)
            OvalPainter.draw(
                Canvas(out).apply { density = Bitmap.DENSITY_NONE },
                layout,
                ClockFonts.sans(context),
                Triple(
                    DigitalPainter.timeText(at, DateFormat.is24HourFormat(context)),
                    OvalLayout.weekday(at),
                    OvalLayout.dayMonth(at)
                ),
                baked.colors.ink,
                baked.colors.accent,
                baked.colors.secondaryInk
            )
            Timber.d(
                "preview %s %dx%dpx at %s",
                ClockOval.DEFINITION_ID,
                out.width,
                out.height,
                time
            )
            out
        }
    }

    private fun digital(
        definitionId: String,
        spec: FabricSpec,
        baked: BakeResult,
        time: LocalTime
    ): Bitmap {
        val face = DigitalFace.forDefinition(definitionId)
        val layout = DigitalLayout.of(spec)
        val colors = baked.colors
        val wave = if (face.wave) {
            WaveBaker.bake(layout.width, layout.waveHeightPx, colors.accent, layout.bottomRadiusPx)
        } else {
            null
        }
        val at = LocalDate.now().atTime(time)
        val out = baked.bitmap.copy(Bitmap.Config.ARGB_8888, true)
        DigitalPainter.draw(
            Canvas(out).apply { density = Bitmap.DENSITY_NONE },
            layout,
            face.typeface(context),
            DigitalPainter.timeText(at, DateFormat.is24HourFormat(context)),
            DigitalPainter.dateText(at),
            colors.ink,
            colors.secondaryInk,
            wave
        )
        Timber.d("preview %s %s %dpx at %s", definitionId, face, out.width, time)
        return out
    }

    companion object {
        /** Bake key for the preview: one texture offset, separate from real widgets. */
        const val PREVIEW_ID = "preview"

        private const val DEG_PER_HOUR = 30f
        private const val DEG_PER_MINUTE = 6f
        private const val MINUTES_PER_HOUR = 60f
        private const val HOURS_ON_DIAL = 12

        /** Hour and minute hand angles in degrees clockwise from 12, as `AnalogClock` turns them. */
        fun handAngles(time: LocalTime): Pair<Float, Float> {
            val minutes = time.minute + time.second / MINUTES_PER_HOUR
            val hour = (time.hour % HOURS_ON_DIAL + minutes / MINUTES_PER_HOUR) * DEG_PER_HOUR
            return hour to minutes * DEG_PER_MINUTE
        }

        /** A copy of [cloth] with the dial and hands centred on it; [cloth] stays untouched. */
        fun compose(cloth: Bitmap, clock: ClockBitmaps, time: LocalTime): Bitmap {
            val out = cloth.copy(Bitmap.Config.ARGB_8888, true)
            // No density scaling: the cloth and the clock bitmaps are already in pixels.
            val canvas = Canvas(out).apply { density = Bitmap.DENSITY_NONE }
            val cx = out.width / 2f
            val cy = out.height / 2f
            val left = cx - clock.dial.width / 2f
            val top = cy - clock.dial.height / 2f
            val (hour, minute) = handAngles(time)
            canvas.drawBitmap(clock.dial, left, top, null)
            canvas.save()
            canvas.rotate(hour, cx, cy)
            canvas.drawBitmap(clock.hour, left, top, null)
            canvas.restore()
            canvas.save()
            canvas.rotate(minute, cx, cy)
            canvas.drawBitmap(clock.minute, left, top, null)
            canvas.restore()
            return out
        }
    }
}
