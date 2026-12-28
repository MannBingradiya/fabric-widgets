package com.widgets.widgetsapp.widgets.preview

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.format.DateFormat
import com.widgets.widgetsapp.core.fabric.engine.BakeResult
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.core.fabric.engine.PatchShape
import com.widgets.widgetsapp.widgets.R
import com.widgets.widgetsapp.widgets.battery.BatteryDots
import com.widgets.widgetsapp.widgets.battery.BatteryInk
import com.widgets.widgetsapp.widgets.battery.BatteryLabels
import com.widgets.widgetsapp.widgets.battery.BatteryPainter
import com.widgets.widgetsapp.widgets.battery.BatteryRing
import com.widgets.widgetsapp.widgets.battery.SystemBatteryReader
import com.widgets.widgetsapp.widgets.calendar.CalendarInk
import com.widgets.widgetsapp.widgets.calendar.CalendarOval
import com.widgets.widgetsapp.widgets.calendar.CalendarPainter
import com.widgets.widgetsapp.widgets.calendar.CalendarVertical
import com.widgets.widgetsapp.widgets.calendar.OvalCalendarLayout
import com.widgets.widgetsapp.widgets.calendar.VerticalCalendarLayout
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
import com.widgets.widgetsapp.widgets.provider.WidgetProviders
import com.widgets.widgetsapp.widgets.render.PatchPixels
import com.widgets.widgetsapp.widgets.shortcut.AppShortcut
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutOptions
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutPainter
import com.widgets.widgetsapp.widgets.shortcut.ShortcutInk
import com.widgets.widgetsapp.widgets.shortcut.ShortcutTile
import com.widgets.widgetsapp.widgets.shortcut.SystemInstalledApps
import com.widgets.widgetsapp.widgets.ui.weatherBitmap
import com.widgets.widgetsapp.widgets.weather.WeatherFeed
import com.widgets.widgetsapp.widgets.weather.WeatherForecast
import com.widgets.widgetsapp.widgets.weather.WeatherNow
import com.widgets.widgetsapp.widgets.weather.WeatherSample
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
 * analog dial and hands, a digital time, date and wave, the oval clock, a calendar, a battery
 * face at the current level, a weather face with sample weather, or an app shortcut tile), in
 * the provider's shape and cell ratio and in the colours guarded against the baked pixels, so the
 * preview matches the widget. [today] is the date the faces show (golden tests fix it).
 */
class PreviewRenderer(
    private val renderer: FabricRenderer,
    private val context: Context,
    private val dispatcher: CoroutineDispatcher,
    private val today: () -> LocalDate = LocalDate::now
) {
    @Inject
    constructor(renderer: FabricRenderer, @ApplicationContext context: Context) :
        this(renderer, context, Dispatchers.Default)

    suspend fun render(
        definitionId: String,
        choice: FabricChoice,
        frame: PreviewFrame,
        time: LocalTime,
        app: AppShortcutOptions? = null
    ): Bitmap {
        val side = max(1, (frame.sizeDp * frame.density).roundToInt())
        val provider = WidgetProviders.forDefinition(definitionId)
        val (w, h) = frameSize(side, provider?.sizeClass)
        val shape = provider?.shape ?: PatchShape.ROUNDED_RECT
        val spec = choice.toSpec(w, h, frame.density, PREVIEW_ID, frame.night, shape)
        val baked = renderer.bake(spec)
        return withContext(dispatcher) {
            when (definitionId) {
                in ClockDigital.DEFINITION_IDS -> digital(definitionId, spec, baked, time)
                ClockOval.DEFINITION_ID -> oval(spec, baked, time)
                CalendarVertical.DEFINITION_ID, CalendarOval.DEFINITION_ID ->
                    calendar(definitionId, spec, baked)
                BatteryRing.DEFINITION_ID, BatteryDots.DEFINITION_ID ->
                    battery(definitionId, spec, baked)
                AppShortcut.DEFINITION_ID -> shortcut(spec, baked, app)
                WeatherNow.DEFINITION_ID, WeatherForecast.DEFINITION_ID ->
                    weather(definitionId, spec, baked)
                else -> analog(definitionId, choice, frame.densityDpi, spec, baked, time)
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

    /** The oval clock (`clock-ov0`). */
    private fun oval(spec: FabricSpec, baked: BakeResult, time: LocalTime): Bitmap {
        val at = today().atTime(time)
        val out = baked.bitmap.copy(Bitmap.Config.ARGB_8888, true)
        OvalPainter.draw(
            Canvas(out).apply { density = Bitmap.DENSITY_NONE },
            OvalLayout.of(spec),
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
        Timber.d("preview %s %dx%dpx at %s", ClockOval.DEFINITION_ID, out.width, out.height, time)
        return out
    }

    /** The calendars (`cal-cal1` vertical, `cal-cal5` oval), on today's date. */
    private fun calendar(definitionId: String, spec: FabricSpec, baked: BakeResult): Bitmap {
        val out = baked.bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out).apply { density = Bitmap.DENSITY_NONE }
        val fonts = ClockFonts.serif(context) to ClockFonts.sans(context)
        val c = baked.colors
        val ink = CalendarInk(c.ink, c.secondaryInk, c.accent)
        val date = today()
        if (definitionId == CalendarOval.DEFINITION_ID) {
            CalendarPainter.drawOval(canvas, OvalCalendarLayout.of(spec), fonts, date, ink)
        } else {
            CalendarPainter.drawVertical(canvas, VerticalCalendarLayout.of(spec), fonts, date, ink)
        }
        Timber.d("preview %s %dx%dpx", definitionId, out.width, out.height)
        return out
    }

    /** The battery faces (`bat-bat0` ring, `bat-bat1` dots) at the phone's current level. */
    private fun battery(definitionId: String, spec: FabricSpec, baked: BakeResult): Bitmap {
        val patch = PatchPixels.of(spec)
        val c = baked.colors
        val ink = BatteryInk(c.ink, c.secondaryInk, c.accent)
        val state = SystemBatteryReader.read(context)
        val sans = ClockFonts.sans(context)
        val face = if (definitionId == BatteryDots.DEFINITION_ID) {
            val labels = BatteryLabels(
                context.getString(R.string.battery_charging),
                context.getString(R.string.battery_on_battery)
            )
            BatteryPainter.dots(patch, sans, state, ink, labels, spec.density)
        } else {
            BatteryPainter.ring(patch, sans, state, ink)
        }
        val out = baked.bitmap.copy(Bitmap.Config.ARGB_8888, true)
        Canvas(out).apply { density = Bitmap.DENSITY_NONE }
            .drawBitmap(face, patch.left.toFloat(), patch.top.toFloat(), null)
        Timber.d("preview %s %dx%dpx", definitionId, out.width, out.height)
        return out
    }

    /** The weather faces with the prototype's sample weather ([WeatherSample]), never real data. */
    private fun weather(definitionId: String, spec: FabricSpec, baked: BakeResult): Bitmap {
        val patch = PatchPixels.of(spec)
        val locale = context.resources.configuration.locales[0]
        val view = WeatherSample.view(today(), WeatherFeed.labels(context), locale)
        val face = weatherBitmap(context, definitionId, patch, baked.colors, view, spec.density)
        val out = baked.bitmap.copy(Bitmap.Config.ARGB_8888, true)
        Canvas(out).apply { density = Bitmap.DENSITY_NONE }
            .drawBitmap(face, patch.left.toFloat(), patch.top.toFloat(), null)
        Timber.d("preview %s %dx%dpx", definitionId, out.width, out.height)
        return out
    }

    /** The shortcut tile for [app] (its icon and name), or the placeholder when none is chosen. */
    private fun shortcut(spec: FabricSpec, baked: BakeResult, app: AppShortcutOptions?): Bitmap {
        val patch = PatchPixels.of(spec)
        val resolved = app?.let { SystemInstalledApps.resolve(context, it) }
        val tile = if (resolved != null) {
            ShortcutTile.Icon(resolved.label, resolved.icon)
        } else {
            ShortcutTile.Placeholder(context.getString(R.string.app_shortcut_preview), false)
        }
        val face = AppShortcutPainter.paint(
            patch,
            ClockFonts.sans(context),
            tile,
            ShortcutInk(baked.colors.ink, baked.colors.accent)
        )
        val out = baked.bitmap.copy(Bitmap.Config.ARGB_8888, true)
        Canvas(out).apply { density = Bitmap.DENSITY_NONE }
            .drawBitmap(face, patch.left.toFloat(), patch.top.toFloat(), null)
        Timber.d(
            "preview %s %dx%dpx icon=%b",
            AppShortcut.DEFINITION_ID,
            out.width,
            out.height,
            resolved != null
        )
        return out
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
        val at = today().atTime(time)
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
        /**
         * The preview's pixel size for a provider size class (`CxR`): the longer side is [side],
         * the other follows the cell ratio. No size class gives a square.
         */
        fun frameSize(side: Int, sizeClass: String?): Pair<Int, Int> {
            val cells = sizeClass?.split('x')?.mapNotNull { it.toIntOrNull() }
            if (cells == null || cells.size != 2 || cells.any { it < 1 }) return side to side
            val (cols, rows) = cells
            return if (cols >= rows) {
                side to max(1, side * rows / cols)
            } else {
                max(1, side * cols / rows) to side
            }
        }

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
