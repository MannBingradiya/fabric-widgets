package com.widgets.widgetsapp.widgets.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import com.widgets.widgetsapp.core.fabric.color.ResolvedColors
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.widgets.R
import com.widgets.widgetsapp.widgets.clock.ClockFonts
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.render.PatchPixels
import com.widgets.widgetsapp.widgets.render.WidgetState
import com.widgets.widgetsapp.widgets.weather.WeatherFeed
import com.widgets.widgetsapp.widgets.weather.WeatherForecast
import com.widgets.widgetsapp.widgets.weather.WeatherInk
import com.widgets.widgetsapp.widgets.weather.WeatherNow
import com.widgets.widgetsapp.widgets.weather.WeatherPainter
import com.widgets.widgetsapp.widgets.weather.WeatherView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/** `wx-wx0` (#154): the baked cloth with the current weather. */
class WeatherNowWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) =
        provideWeather(context, id, WeatherNow.DEFINITION_ID)
}

/** `wx-wx2` (#154): the baked cloth with the three-day forecast. */
class WeatherForecastWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) =
        provideWeather(context, id, WeatherForecast.DEFINITION_ID)
}

/**
 * The weather widgets read the cached report when they render ([WeatherFeed]; the worker fetches
 * and then redraws them). A new report bakes the face again over the same cloth.
 */
private suspend fun GlanceAppWidget.provideWeather(
    context: Context,
    id: GlanceId,
    definitionId: String
) {
    val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
    val deps = WidgetEntryPoint.get(context)
    val state = WidgetState.of(appWidgetId, deps.repository().instance(appWidgetId), definitionId)
    val view = WeatherFeed.load(context)
    Timber.d("weather provideGlance id=%d %s %s", appWidgetId, definitionId, view::class.simpleName)
    provideContent { WeatherCloth(state, deps, definitionId, view) }
}

@Composable
private fun WeatherCloth(
    state: WidgetState,
    deps: WidgetEntryPoint,
    definitionId: String,
    view: WeatherView
) {
    FabricCloth(
        state,
        deps.renderer(),
        prepare = { c, spec, colors -> weatherFace(c, definitionId, spec, colors, view) },
        face = { face, _ -> PatchImage(face) },
        faceKey = view
    )
}

/** Bakes the weather face for [definitionId] off the main thread. */
internal suspend fun weatherFace(
    context: Context,
    definitionId: String,
    spec: FabricSpec,
    colors: ResolvedColors,
    view: WeatherView
): PatchBitmap = withContext(Dispatchers.Default) {
    val patch = PatchPixels.of(spec)
    val bitmap = weatherBitmap(context, definitionId, patch, colors, view, spec.density)
    val description = when (view) {
        is WeatherView.Message -> view.text
        is WeatherView.Ready -> context.getString(
            R.string.weather_description,
            view.place,
            view.temperature,
            view.condition
        )
    }
    Timber.d("weather face %s %dx%dpx", definitionId, patch.width, patch.height)
    PatchBitmap(patch, bitmap, description)
}

/** The face bitmap; shared with the previews so both draw the same. */
internal fun weatherBitmap(
    context: Context,
    definitionId: String,
    patch: PatchPixels,
    colors: ResolvedColors,
    view: WeatherView,
    density: Float
): Bitmap {
    val ink = WeatherInk(colors.ink, colors.secondaryInk, colors.accent)
    val sans = ClockFonts.sans(context)
    return when (view) {
        is WeatherView.Message -> WeatherPainter.message(patch, sans, view.text, ink, density)
        is WeatherView.Ready -> {
            val shown =
                view.updatedAt?.let { view.copy(updatedAt = WeatherFeed.updated(context, it)) }
                    ?: view
            if (definitionId == WeatherForecast.DEFINITION_ID) {
                WeatherPainter.forecast(patch, sans, shown, ink, density)
            } else {
                WeatherPainter.now(patch, sans, shown, ink, density)
            }
        }
    }
}
