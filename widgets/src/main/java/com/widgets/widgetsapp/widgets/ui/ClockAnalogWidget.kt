package com.widgets.widgetsapp.widgets.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.LocalAppWidgetOptions
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.widgets.widgetsapp.core.fabric.color.ColorResolver
import com.widgets.widgetsapp.core.fabric.color.ResolvedColors
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.widgets.R
import com.widgets.widgetsapp.widgets.clock.AnalogDial
import com.widgets.widgetsapp.widgets.clock.ClockAnalog
import com.widgets.widgetsapp.widgets.clock.ClockBaker
import com.widgets.widgetsapp.widgets.clock.ClockBitmaps
import com.widgets.widgetsapp.widgets.clock.ClockFonts
import com.widgets.widgetsapp.widgets.clock.ClockGeometry
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.render.MainSize
import com.widgets.widgetsapp.widgets.render.SettledBake
import com.widgets.widgetsapp.widgets.render.WidgetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * `clock-an0` and `clock-an1`: the baked cloth at the exact widget size (01 §5 render path) with
 * a system-driven `AnalogClock` on it (W1), its dial picked by the stored definition (W2a). The
 * cached bake or the never-blank fallback shows first; the bake and the dial and hand bitmaps run
 * off the main thread and replace it. The clock uses the text
 * colours guarded against the baked pixels (`BakeResult.colors`). No second hand (01 §5). A
 * widget without an instance row shows the fallback cloth and a set-up note; a tap opens set-up.
 * Glance draws one copy per launcher size; only the main size ([MainSize], #96) is baked, the
 * others show the cached bake or the fallback, with the clock in the plain resolved colours. A
 * size that is not cached waits for the size to settle first ([SettledBake], #102).
 */
class ClockAnalogWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val deps = WidgetEntryPoint.get(context)
        val state = WidgetState.of(appWidgetId, deps.repository().instance(appWidgetId))
        Timber.d(
            "analog provideGlance id=%d %s claimed=%s",
            appWidgetId,
            state.definitionId,
            state.claimed
        )
        provideContent { Cloth(state, deps.renderer()) }
    }
}

@Composable
private fun Cloth(state: WidgetState, renderer: FabricRenderer) {
    val context = LocalContext.current
    val size = LocalSize.current
    val night = WidgetState.isNight(context.resources.configuration)
    val density = context.resources.displayMetrics.density
    val options = LocalAppWidgetOptions.current
    val main = remember(options) { MainSize.fromOptions(options) }
    val bakeHere = MainSize.isMain(MainSize.Box(size.width.value, size.height.value), main)
    val spec = remember(size, night) {
        state.spec(size.width.value, size.height.value, density, night)
    }
    var bitmap by remember(spec) { mutableStateOf(renderer.placeholder(spec)) }
    var clock by remember(spec) { mutableStateOf<ClockBitmaps?>(null) }
    if (state.claimed) {
        LaunchedEffect(spec, bakeHere) {
            val colors = if (bakeHere) {
                val cached = renderer.cached(spec) != null
                // Decode this bake's tiles while the size settles (#120).
                if (!cached) renderer.prefetch(spec)
                val result = SettledBake.run(cached) { renderer.bake(spec) }
                bitmap = result.bitmap
                result.colors
            } else {
                Timber.v("analog id=%d size %s not main: no bake", state.appWidgetId, size)
                ColorResolver.resolve(spec.normalized().colors)
            }
            clock = bakeClock(context, spec, colors, state.definitionId)
        }
    }
    val box = if (state.claimed) {
        GlanceModifier.fillMaxSize()
    } else {
        GlanceModifier.fillMaxSize().clickable(actionStartActivity(setUpIntent(context, state)))
    }
    Box(modifier = box, contentAlignment = Alignment.Center) {
        Image(
            provider = ImageProvider(bitmap),
            contentDescription = null,
            modifier = GlanceModifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds
        )
        clock?.let { ClockHands(it, ClockGeometry.sideDp(spec)) }
        if (!state.claimed) {
            val ink = ColorResolver.resolve(spec.colors).ink
            Text(
                text = context.getString(R.string.widget_not_set_up),
                modifier = GlanceModifier.padding(16.dp),
                style = TextStyle(
                    color = ColorProvider(Color(ink or OPAQUE)),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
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

/** Opens set-up for a widget that has no row (added before the pin flow finished). */
private fun setUpIntent(context: Context, state: WidgetState): Intent = Intent()
    .setComponent(ComponentName(context.packageName, ClockAnalog.CONFIGURE_ACTIVITY))
    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, state.appWidgetId)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private const val OPAQUE = -0x1000000
