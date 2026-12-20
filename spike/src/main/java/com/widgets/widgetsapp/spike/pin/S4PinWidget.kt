package com.widgets.widgetsapp.spike.pin

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.widgets.widgetsapp.spike.bake.ClothPresets
import timber.log.Timber

/** Spike S4 (debug only): shows how this instance was configured (claimed pending row or quick-pick). */
class S4PinWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val how = SpikePins.instances[appWidgetId] ?: "not configured"
        Timber.i("S4 provideGlance appWidgetId=%d %s", appWidgetId, how)
        val swatch = ClothPresets.IVORY.light
        provideContent {
            Box(
                modifier = GlanceModifier.fillMaxSize().background(
                    ColorProvider(Color(swatch.base))
                ).padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "S4 #$appWidgetId\n$how",
                    style = TextStyle(fontSize = 14.sp, color = ColorProvider(Color(swatch.ink)))
                )
            }
        }
    }
}

class S4PinWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = S4PinWidget()
}
