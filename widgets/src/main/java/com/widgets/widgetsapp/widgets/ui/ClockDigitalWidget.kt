package com.widgets.widgetsapp.widgets.ui

import android.content.Context
import android.graphics.Bitmap
import android.util.TypedValue
import android.view.View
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
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.widgets.R
import com.widgets.widgetsapp.widgets.clock.ClockDigital
import com.widgets.widgetsapp.widgets.clock.DigitalFace
import com.widgets.widgetsapp.widgets.clock.DigitalLayout
import com.widgets.widgetsapp.widgets.clock.WaveBaker
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.render.WidgetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/** What the digital face needs once the cloth is baked: layout, colours and the optional wave. */
internal data class DigitalLook(
    val face: DigitalFace,
    val layout: DigitalLayout,
    val colors: ResolvedColors,
    val wave: Bitmap?
)

/**
 * `clock-dg0` and `clock-dg1` (W2b): the baked cloth ([FabricCloth]) with system-driven
 * `TextClock`s for the time and date on the patch. The stored definition picks the face
 * ([DigitalFace]: font, wave). The time follows the phone's 12/24-hour setting. Text uses the
 * colours guarded against the baked pixels: ink for the time, secondary ink for the date.
 */
class ClockDigitalWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val deps = WidgetEntryPoint.get(context)
        val state = WidgetState.of(
            appWidgetId,
            deps.repository().instance(appWidgetId),
            ClockDigital.DEFINITION_ID
        )
        Timber.d(
            "digital provideGlance id=%d %s claimed=%s",
            appWidgetId,
            state.definitionId,
            state.claimed
        )
        provideContent {
            FabricCloth(
                state,
                deps.renderer(),
                prepare = { _, spec, colors -> look(state.definitionId, spec, colors) },
                face = { look, _ -> DigitalText(look) }
            )
        }
    }
}

private suspend fun look(
    definitionId: String,
    spec: FabricSpec,
    colors: ResolvedColors
): DigitalLook = withContext(Dispatchers.Default) {
    val face = DigitalFace.forDefinition(definitionId)
    val layout = DigitalLayout.of(spec)
    val wave = if (face.wave) {
        WaveBaker.bake(layout.width, layout.waveHeightPx, colors.accent, layout.bottomRadiusPx)
    } else {
        null
    }
    Timber.d(
        "digital face %s %dx%dpx time %.0fpx",
        face,
        layout.width,
        layout.height,
        layout.timePx
    )
    DigitalLook(face, layout, colors, wave)
}

/** The face's layout on the patch: sizes in pixels, colours, padding and the wave. */
@Composable
private fun DigitalText(look: DigitalLook) {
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

private fun remoteViews(context: Context, look: DigitalLook): RemoteViews {
    val l = look.layout
    return RemoteViews(context.packageName, look.face.layout).apply {
        setViewPadding(R.id.clock_dg_content, l.paddingPx, l.paddingPx, l.paddingPx, l.paddingPx)
        setTextViewTextSize(R.id.clock_dg_time, TypedValue.COMPLEX_UNIT_PX, l.timePx)
        setTextViewTextSize(R.id.clock_dg_date, TypedValue.COMPLEX_UNIT_PX, l.datePx)
        setTextColor(R.id.clock_dg_time, look.colors.ink or OPAQUE)
        setTextColor(R.id.clock_dg_date, look.colors.secondaryInk or OPAQUE)
        look.wave?.let {
            setImageViewBitmap(R.id.clock_dg_wave, it)
            setViewLayoutHeight(
                R.id.clock_dg_wave,
                l.waveHeightPx.toFloat(),
                TypedValue.COMPLEX_UNIT_PX
            )
            setViewVisibility(R.id.clock_dg_wave, View.VISIBLE)
        }
    }
}
