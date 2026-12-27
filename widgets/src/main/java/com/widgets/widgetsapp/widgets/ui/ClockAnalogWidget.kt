package com.widgets.widgetsapp.widgets.ui

import android.content.Context
import android.graphics.drawable.Icon
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.size
import com.widgets.widgetsapp.core.fabric.color.ResolvedColors
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.widgets.R
import com.widgets.widgetsapp.widgets.clock.AnalogDial
import com.widgets.widgetsapp.widgets.clock.ClockAnalog
import com.widgets.widgetsapp.widgets.clock.ClockBaker
import com.widgets.widgetsapp.widgets.clock.ClockBitmaps
import com.widgets.widgetsapp.widgets.clock.ClockFonts
import com.widgets.widgetsapp.widgets.clock.ClockGeometry
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.render.WidgetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * `clock-an0` and `clock-an1`: the baked cloth ([FabricCloth]) with a system-driven `AnalogClock`
 * on it (W1), its dial picked by the stored definition (W2a). The dial and hand bitmaps use the
 * text colours guarded against the baked pixels. No second hand (01 §5).
 */
class ClockAnalogWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val deps = WidgetEntryPoint.get(context)
        val state = WidgetState.of(
            appWidgetId,
            deps.repository().instance(appWidgetId),
            ClockAnalog.DEFINITION_ID
        )
        Timber.d(
            "analog provideGlance id=%d %s claimed=%s",
            appWidgetId,
            state.definitionId,
            state.claimed
        )
        provideContent {
            FabricCloth(
                state,
                deps.renderer(),
                prepare = { c, spec, colors -> bakeClock(c, spec, colors, state.definitionId) },
                face = { clock, spec -> ClockHands(clock, ClockGeometry.sideDp(spec)) }
            )
        }
    }
}

/** The definition's dial and hands for [spec], off the main thread. */
private suspend fun bakeClock(
    context: Context,
    spec: FabricSpec,
    colors: ResolvedColors,
    definitionId: String
): ClockBitmaps = withContext(Dispatchers.Default) {
    ClockBaker.bake(
        ClockGeometry.sidePx(spec),
        context.resources.displayMetrics.densityDpi,
        colors.ink,
        colors.accent,
        AnalogDial.forDefinition(definitionId),
        ClockFonts.serif(context)
    )
}

/** The `AnalogClock` with the baked dial and hands; the system moves the hands. */
@Composable
private fun ClockHands(clock: ClockBitmaps, sideDp: Float) {
    val context = LocalContext.current
    val views = remember(clock) {
        RemoteViews(context.packageName, R.layout.widget_clock_an0).apply {
            setIcon(R.id.clock_an0_analog, "setDial", Icon.createWithBitmap(clock.dial))
            setIcon(R.id.clock_an0_analog, "setHourHand", Icon.createWithBitmap(clock.hour))
            setIcon(R.id.clock_an0_analog, "setMinuteHand", Icon.createWithBitmap(clock.minute))
        }
    }
    AndroidRemoteViews(remoteViews = views, modifier = GlanceModifier.size(sideDp.dp))
}
