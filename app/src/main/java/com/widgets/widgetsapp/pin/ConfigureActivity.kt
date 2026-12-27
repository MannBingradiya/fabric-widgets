package com.widgets.widgetsapp.pin

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.SettingsRepository
import com.widgets.widgetsapp.feature.theme.SettingsTheme
import com.widgets.widgetsapp.ui.configure.AppPickerScreen
import com.widgets.widgetsapp.ui.configure.QuickPickScreen
import com.widgets.widgetsapp.widgets.pin.QuickPick
import com.widgets.widgetsapp.widgets.pin.SetUpFlow
import com.widgets.widgetsapp.widgets.pin.SetUpStep
import com.widgets.widgetsapp.widgets.shortcut.AppShortcut
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Pin flow steps 4 to 7 (01 §5). Started by the launcher (or by tapping a widget that is not set
 * up). Claims the pending placement; without one, shows the quick-pick. An app shortcut also gets
 * the app picker (after the quick-pick, on a tap that asks for it, or when reconfigured). The
 * decisions are in [SetUpFlow]; this activity only shows its steps. Starts with
 * `RESULT_CANCELED`, so leaving with back cancels the placement. Edge-to-edge with system back
 * only (S8): no orientation lock, no back override.
 */
@AndroidEntryPoint
class ConfigureActivity : ComponentActivity() {
    @Inject
    lateinit var flow: SetUpFlow

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        setResult(RESULT_CANCELED, result(appWidgetId))
        Timber.i("ConfigureActivity started id=%d", appWidgetId)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            Timber.w(IllegalStateException("no appWidgetId"), "ConfigureActivity closed")
            finish()
            return
        }
        val pickApp = intent.getBooleanExtra(AppShortcut.EXTRA_PICK_APP, false)
        lifecycleScope.launch {
            show(appWidgetId, flow.start(this@ConfigureActivity, appWidgetId, pickApp))
        }
    }

    /** Shows [step]; each pick asks [flow] for the next one. */
    private fun show(appWidgetId: Int, step: SetUpStep) {
        when (step) {
            SetUpStep.Done -> done(appWidgetId)
            SetUpStep.QuickPick -> themed {
                QuickPickScreen(QuickPick.OPTIONS) { option ->
                    next(appWidgetId) { flow.fabricChosen(this, appWidgetId, option.choice) }
                }
            }
            is SetUpStep.PickApp -> themed {
                AppPickerScreen { app ->
                    next(appWidgetId) { flow.appChosen(this, appWidgetId, step, app.app) }
                }
            }
        }
    }

    private fun next(appWidgetId: Int, block: suspend ConfigureActivity.() -> SetUpStep) {
        lifecycleScope.launch { show(appWidgetId, block()) }
    }

    private fun themed(content: @Composable () -> Unit) {
        setContent {
            val settings by settingsRepository.settings.collectAsState(AppSettings())
            SettingsTheme(settings) { content() }
        }
    }

    private fun done(appWidgetId: Int) {
        setResult(RESULT_OK, result(appWidgetId))
        Timber.i("ConfigureActivity done id=%d", appWidgetId)
        finish()
    }

    private fun result(appWidgetId: Int) =
        Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
}
