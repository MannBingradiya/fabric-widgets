package com.widgets.widgetsapp.widgets.ui

import android.content.Context
import android.util.TypedValue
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
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import com.widgets.widgetsapp.core.fabric.color.ResolvedColors
import com.widgets.widgetsapp.core.fabric.engine.PatchShape
import com.widgets.widgetsapp.widgets.R
import com.widgets.widgetsapp.widgets.clock.ClockOval
import com.widgets.widgetsapp.widgets.clock.OvalLayout
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.render.WidgetState
import timber.log.Timber

/** What the oval face needs once the cloth is baked. */
internal data class OvalLook(val layout: OvalLayout, val colors: ResolvedColors)

/**
 * `clock-ov0` (W2c): the cloth baked as a pill ([FabricCloth]) with system-driven `TextClock`s in
 * one centred row: the time, then the weekday over the day and month. The time follows the
 * phone's 12/24-hour setting. Colours are guarded against the baked pixels: ink for the time,
 * accent for the weekday, secondary ink for the date.
 */
class ClockOvalWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val deps = WidgetEntryPoint.get(context)
        val state = WidgetState.of(
            appWidgetId,
            deps.repository().instance(appWidgetId),
            ClockOval.DEFINITION_ID
        )
        Timber.d("oval provideGlance id=%d claimed=%s", appWidgetId, state.claimed)
        provideContent {
            FabricCloth(
                state,
                deps.renderer(),
                prepare = { _, spec, colors ->
                    val layout = OvalLayout.of(spec)
                    Timber.d(
                        "oval face %dx%dpx time %.0fpx",
                        layout.width,
                        layout.height,
                        layout.timePx
                    )
                    OvalLook(layout, colors)
                },
                face = { look, _ -> OvalText(look) },
                shape = PatchShape.PILL
            )
        }
    }
}

@Composable
private fun OvalText(look: OvalLook) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val l = look.layout
    val views = remember(look) { remoteViews(context, look) }
    Box(
        modifier = GlanceModifier.fillMaxSize()
            .padding(start = (l.left / density).dp, top = (l.top / density).dp),
        contentAlignment = Alignment.TopStart
    ) {
        AndroidRemoteViews(
            remoteViews = views,
            modifier = GlanceModifier.size((l.width / density).dp, (l.height / density).dp)
        )
    }
}

private fun remoteViews(context: Context, look: OvalLook): RemoteViews {
    val l = look.layout
    val px = TypedValue.COMPLEX_UNIT_PX
    return RemoteViews(context.packageName, R.layout.widget_clock_ov0).apply {
        setTextViewTextSize(R.id.clock_ov_time, px, l.timePx)
        setTextViewTextSize(R.id.clock_ov_weekday, px, l.smallPx)
        setTextViewTextSize(R.id.clock_ov_date, px, l.smallPx)
        setViewLayoutMargin(
            R.id.clock_ov_column,
            RemoteViews.MARGIN_START,
            l.gapPx.toFloat(),
            px
        )
        setTextColor(R.id.clock_ov_time, look.colors.ink or OPAQUE)
        setTextColor(R.id.clock_ov_weekday, look.colors.accent or OPAQUE)
        setTextColor(R.id.clock_ov_date, look.colors.secondaryInk or OPAQUE)
    }
}
