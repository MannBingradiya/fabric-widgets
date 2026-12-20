package com.widgets.widgetsapp.spike.pin

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.widgets.widgetsapp.spike.bake.ClothPresets
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Spike S4 + S8 stub of `ConfigureActivity` (01 §5 steps 4 to 7). Claims a fresh pending placement for
 * the provider in one step, or shows a quick-pick. Starts with `RESULT_CANCELED`, so back or a crash
 * cancels the placement. Edge-to-edge with `safeDrawing` insets; back uses `BackHandler` (S8).
 */
class S4ConfigureActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        appWidgetId =
            intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            )
        Timber.i("S4 ConfigureActivity started appWidgetId=%d", appWidgetId)
        setResult(RESULT_CANCELED, resultIntent())
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            Timber.w(IllegalStateException("no appWidgetId"), "S4 configure without appWidgetId")
            finish()
            return
        }
        val pending = SpikePins.pending.claim(SpikePins.PROVIDER_KEY)
        if (pending != null) {
            Timber.i(
                "S4 configure: claimed pending id=%d for appWidgetId=%d",
                pending.id,
                appWidgetId
            )
            complete("claimed:${pending.definitionId}")
            return
        }
        Timber.i("S4 configure: no fresh pending, quick-pick for appWidgetId=%d", appWidgetId)
        setContent { MaterialTheme { QuickPick() } }
    }

    @Composable
    private fun QuickPick() {
        BackHandler {
            Timber.i(
                "S4 configure: back pressed, placement cancelled for appWidgetId=%d",
                appWidgetId
            )
            finish()
        }
        InsetsLog("S4 configure")
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Column(
                modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Quick-pick for widget $appWidgetId",
                    style = MaterialTheme.typography.titleLarge
                )
                ClothPresets.SPIKE_SET.forEach { preset ->
                    Button(onClick = { complete("quick-pick:${preset.key}") }) { Text(preset.key) }
                }
            }
        }
    }

    private fun complete(how: String) {
        Timber.v("complete %s", how)
        SpikePins.instances[appWidgetId] = how
        setResult(RESULT_OK, resultIntent())
        val id = appWidgetId
        val app = applicationContext
        SpikePins.scope.launch {
            runCatching {
                S4PinWidget().update(app, GlanceAppWidgetManager(app).getGlanceIdBy(id))
            }.onFailure { Timber.e(it, "S4 widget update failed for appWidgetId=%d", id) }
        }
        Timber.i("S4 configure: RESULT_OK appWidgetId=%d %s", appWidgetId, how)
        finish()
    }

    private fun resultIntent() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
}
