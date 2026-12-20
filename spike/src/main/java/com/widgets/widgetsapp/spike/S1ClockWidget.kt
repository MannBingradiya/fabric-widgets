package com.widgets.widgetsapp.spike

import android.content.Context
import android.graphics.drawable.Icon
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.fillMaxSize
import com.widgets.widgetsapp.spike.bake.ClockBaker
import com.widgets.widgetsapp.spike.bake.ClockFace
import com.widgets.widgetsapp.spike.bake.ClothBaker
import com.widgets.widgetsapp.spike.bake.ClothPresets
import com.widgets.widgetsapp.spike.bake.ClothSpec
import com.widgets.widgetsapp.spike.bake.ColorMath
import com.widgets.widgetsapp.spike.bake.StitchStyle
import com.widgets.widgetsapp.spike.bake.TileStore
import kotlin.math.max
import kotlin.math.min
import kotlin.system.measureNanoTime
import timber.log.Timber

/**
 * Spikes S1 + S3 (debug only): a 4x2 widget built as [AndroidRemoteViews] (`spike_s1_clock.xml`).
 * S1: `AnalogClock` with baked dial ticks and hands (prototype dial 0) over a baked Ivory cloth.
 * S3: `TextClock` in bundled DM Sans. Even appWidgetIds draw Light, odd ones Dark, so 2 instances
 * show both.
 */
class S1ClockWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        Timber.i("S1 provideGlance appWidgetId=%d", appWidgetId)
        provideContent { Content(appWidgetId) }
    }

    @Composable
    private fun Content(appWidgetId: Int) {
        val context = LocalContext.current
        val size = LocalSize.current
        val views = remember(size) { build(context, appWidgetId, size) }
        AndroidRemoteViews(remoteViews = views, modifier = GlanceModifier.fillMaxSize())
    }

    private fun build(context: Context, appWidgetId: Int, size: DpSize): RemoteViews {
        val dark = appWidgetId % 2 == 1
        val preset = ClothPresets.IVORY
        val swatch = if (dark) preset.dark else preset.light
        val metrics = context.resources.displayMetrics
        val side = analogSideDp(size.width.value, size.height.value)
        val sidePx = max(1, (side * metrics.density).toInt())
        val views = RemoteViews(context.packageName, R.layout.spike_s1_clock)
        val ms = measureNanoTime {
            val bg = ClothBaker(TileStore(context.assets))
                .bake(
                    ClothSpec(preset, StitchStyle.RUN, dark),
                    size.width.value,
                    size.height.value,
                    metrics.density
                )
            val clock = ClockBaker(sidePx, metrics.densityDpi)
            views.setImageViewBitmap(R.id.s1_bg, bg)
            views.setIcon(R.id.s1_analog, "setDial", Icon.createWithBitmap(clock.dial(swatch.ink)))
            views.setIcon(
                R.id.s1_analog,
                "setHourHand",
                Icon.createWithBitmap(clock.hand(ClockFace.HOUR, swatch.ink))
            )
            views.setIcon(
                R.id.s1_analog,
                "setMinuteHand",
                Icon.createWithBitmap(clock.hand(ClockFace.MINUTE, swatch.ink))
            )
            views.setIcon(
                R.id.s1_analog,
                "setSecondHand",
                Icon.createWithBitmap(
                    clock.hand(ClockFace.SECOND, swatch.accent, centreDot = swatch.accent)
                )
            )
        } / NANOS_PER_MS
        views.setTextColor(R.id.s1_time, swatch.ink)
        views.setTextColor(R.id.s1_date, ColorMath.alpha(swatch.ink, DATE_OPACITY))
        Timber.d(
            "S1 build id=%d %s %.0fx%.0fdp dial=%dpx in %.1f ms",
            appWidgetId,
            if (dark) "dark" else "light",
            size.width.value,
            size.height.value,
            sidePx,
            ms
        )
        return views
    }

    companion object {
        /** Must match `@dimen/spike_s1_padding`. */
        const val PADDING_DP = 12f
        private const val DATE_OPACITY = 0.7
        private const val NANOS_PER_MS = 1_000_000.0

        /** Side of the square analog clock: the left half of the padded widget, limited by its height. */
        fun analogSideDp(widthDp: Float, heightDp: Float): Float {
            val side = min((widthDp - 2 * PADDING_DP) / 2, heightDp - 2 * PADDING_DP)
            Timber.v("analogSideDp %.1fx%.1f -> %.1f", widthDp, heightDp, side)
            return max(side, 1f)
        }
    }
}

class S1ClockWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = S1ClockWidget()
}
