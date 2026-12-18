package com.widgets.widgetsapp.spike

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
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
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.widgets.widgetsapp.spike.bake.ClothBaker
import com.widgets.widgetsapp.spike.bake.ClothPresets
import com.widgets.widgetsapp.spike.bake.ClothSpec
import com.widgets.widgetsapp.spike.bake.StitchStyle
import com.widgets.widgetsapp.spike.bake.TileStore
import kotlin.system.measureNanoTime
import timber.log.Timber

/**
 * Spike S2 (debug only): a widget whose background is a cloth bitmap baked at the exact widget size.
 * Preset and stitch rotate with the appWidgetId so 6 instances look different. No disk cache: a bake
 * runs when the Glance session starts or the size changes (`remember(size)`); later updates in the
 * same session re-send the kept bitmap without baking.
 */
class S2BakeWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        Timber.i("S2 provideGlance appWidgetId=%d", appWidgetId)
        provideContent { Content(appWidgetId) }
    }

    @Composable
    private fun Content(appWidgetId: Int) {
        val context = LocalContext.current
        val size = LocalSize.current
        val result = remember(size) { bake(context, appWidgetId, size) }
        Box(modifier = GlanceModifier.fillMaxSize()) {
            Image(
                provider = ImageProvider(result.bitmap),
                contentDescription = null,
                modifier = GlanceModifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds
            )
            Text(
                text = result.label,
                style = TextStyle(fontSize = 11.sp),
                modifier = GlanceModifier.padding(16.dp)
            )
        }
    }

    private class Baked(val bitmap: Bitmap, val label: String)

    private fun bake(context: Context, appWidgetId: Int, size: DpSize): Baked {
        val combos = ClothPresets.SPIKE_SET.flatMap { p -> StitchStyle.entries.map { p to it } }
        val (preset, style) = combos[Math.floorMod(appWidgetId, combos.size)]
        val density = context.resources.displayMetrics.density
        var bitmap: Bitmap? = null
        val ms = measureNanoTime {
            bitmap = ClothBaker(TileStore(context.assets))
                .bake(ClothSpec(preset, style), size.width.value, size.height.value, density)
        } / NANOS_PER_MS
        val baked = checkNotNull(bitmap)
        val kb = baked.allocationByteCount / BYTES_PER_KB
        Timber.d(
            "S2 bake id=%d %s %s %.0fx%.0fdp -> %dx%dpx %d KB in %.1f ms",
            appWidgetId,
            preset.key,
            style,
            size.width.value,
            size.height.value,
            baked.width,
            baked.height,
            kb,
            ms
        )
        return Baked(
            baked,
            "S2 #$appWidgetId ${preset.key}/${style.name.lowercase()} ${"%.0f".format(
                ms
            )} ms, $kb KB"
        )
    }

    private companion object {
        const val NANOS_PER_MS = 1_000_000.0
        const val BYTES_PER_KB = 1024
    }
}

class S2BakeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = S2BakeWidget()
}
