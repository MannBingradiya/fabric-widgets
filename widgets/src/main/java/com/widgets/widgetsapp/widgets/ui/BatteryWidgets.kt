package com.widgets.widgetsapp.widgets.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import com.widgets.widgetsapp.core.fabric.color.ResolvedColors
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.widgets.R
import com.widgets.widgetsapp.widgets.battery.BatteryDots
import com.widgets.widgetsapp.widgets.battery.BatteryInk
import com.widgets.widgetsapp.widgets.battery.BatteryLabels
import com.widgets.widgetsapp.widgets.battery.BatteryPainter
import com.widgets.widgetsapp.widgets.battery.BatteryRing
import com.widgets.widgetsapp.widgets.battery.BatteryState
import com.widgets.widgetsapp.widgets.battery.SystemBatteryReader
import com.widgets.widgetsapp.widgets.clock.ClockFonts
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.render.PatchPixels
import com.widgets.widgetsapp.widgets.render.WidgetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/** `bat-bat0` (W3b): the baked cloth with the battery ring face. */
class BatteryRingWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) =
        provideBattery(context, id, BatteryRing.DEFINITION_ID)
}

/** `bat-bat1` (W3b): the baked cloth with the battery dots face. */
class BatteryDotsWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) =
        provideBattery(context, id, BatteryDots.DEFINITION_ID)
}

/**
 * The battery widgets: the battery is read when the widget renders (sticky
 * `ACTION_BATTERY_CHANGED`); a new reading bakes the face again over the same cloth. Colours are
 * guarded against the baked pixels.
 */
private suspend fun GlanceAppWidget.provideBattery(
    context: Context,
    id: GlanceId,
    definitionId: String
) {
    val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
    val deps = WidgetEntryPoint.get(context)
    val state = WidgetState.of(appWidgetId, deps.repository().instance(appWidgetId), definitionId)
    val battery = SystemBatteryReader.read(context)
    Timber.d(
        "battery provideGlance id=%d %s %d%% charging=%s",
        appWidgetId,
        definitionId,
        battery.percent,
        battery.charging
    )
    provideContent { BatteryCloth(state, deps, definitionId, battery) }
}

@Composable
private fun BatteryCloth(
    state: WidgetState,
    deps: WidgetEntryPoint,
    definitionId: String,
    battery: BatteryState
) {
    FabricCloth(
        state,
        deps.renderer(),
        prepare = { c, spec, colors -> batteryFace(c, definitionId, spec, colors, battery) },
        face = { face, _ -> PatchImage(face) },
        faceKey = battery
    )
}

/** Bakes the battery face for [definitionId] off the main thread. */
internal suspend fun batteryFace(
    context: Context,
    definitionId: String,
    spec: FabricSpec,
    colors: ResolvedColors,
    battery: BatteryState
): PatchBitmap = withContext(Dispatchers.Default) {
    val patch = PatchPixels.of(spec)
    val ink = BatteryInk(colors.ink, colors.secondaryInk, colors.accent)
    val labels = BatteryLabels(
        context.getString(R.string.battery_charging),
        context.getString(R.string.battery_on_battery)
    )
    val sans = ClockFonts.sans(context)
    val bitmap = if (definitionId == BatteryDots.DEFINITION_ID) {
        BatteryPainter.dots(patch, sans, battery, ink, labels, spec.density)
    } else {
        BatteryPainter.ring(patch, sans, battery, ink)
    }
    val description = context.getString(
        R.string.battery_description,
        battery.percent,
        if (battery.charging) labels.charging else labels.onBattery
    )
    Timber.d("battery face %s %dx%dpx", definitionId, patch.width, patch.height)
    PatchBitmap(patch, bitmap, description)
}
