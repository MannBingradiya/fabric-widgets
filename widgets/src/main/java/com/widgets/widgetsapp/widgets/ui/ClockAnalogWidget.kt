package com.widgets.widgetsapp.widgets.ui

import android.content.Context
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
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.widgets.widgetsapp.core.fabric.color.ColorResolver
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.widgets.R
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.render.WidgetState
import timber.log.Timber

/**
 * `clock-an0`, P1 skeleton: the baked cloth at the exact widget size (01 §5 render path). The
 * cached bake or the never-blank fallback shows first; the bake runs off the main thread and
 * replaces it. The dial and hands come with W1. A widget without an instance row shows the
 * fallback cloth and a set-up note.
 */
class ClockAnalogWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val deps = WidgetEntryPoint.get(context)
        val state = WidgetState.of(appWidgetId, deps.repository().instance(appWidgetId))
        Timber.d("clock-an0 provideGlance id=%d claimed=%s", appWidgetId, state.claimed)
        provideContent { Cloth(state, deps.renderer()) }
    }
}

@Composable
private fun Cloth(state: WidgetState, renderer: FabricRenderer) {
    val context = LocalContext.current
    val size = LocalSize.current
    val night = WidgetState.isNight(context.resources.configuration)
    val density = context.resources.displayMetrics.density
    val spec = remember(size, night) {
        state.spec(size.width.value, size.height.value, density, night)
    }
    var bitmap by remember(spec) { mutableStateOf(renderer.placeholder(spec)) }
    if (state.claimed) {
        LaunchedEffect(spec) { bitmap = renderer.bake(spec).bitmap }
    }
    Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Image(
            provider = ImageProvider(bitmap),
            contentDescription = null,
            modifier = GlanceModifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds
        )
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

private const val OPAQUE = -0x1000000
