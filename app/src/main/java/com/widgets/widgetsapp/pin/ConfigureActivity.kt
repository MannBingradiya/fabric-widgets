package com.widgets.widgetsapp.pin

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.SettingsRepository
import com.widgets.widgetsapp.feature.theme.SettingsTheme
import com.widgets.widgetsapp.ui.configure.AppPickerScreen
import com.widgets.widgetsapp.ui.configure.QuickPickScreen
import com.widgets.widgetsapp.widgets.pin.PinClaimer
import com.widgets.widgetsapp.widgets.pin.QuickPick
import com.widgets.widgetsapp.widgets.shortcut.AppShortcut
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutSetup
import com.widgets.widgetsapp.widgets.shortcut.LauncherApp
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Pin flow steps 4 to 7 (01 §5). Started by the launcher (or by tapping a widget that is not set
 * up). Claims the pending placement; without one, shows the quick-pick. An app shortcut also gets
 * the app picker (after the quick-pick, on a tap that asks for it, or when reconfigured). Starts with
 * `RESULT_CANCELED`, so leaving with back cancels the placement. Edge-to-edge with system back
 * only (S8): no orientation lock, no back override.
 */
@AndroidEntryPoint
class ConfigureActivity : ComponentActivity() {
    @Inject
    lateinit var claimer: PinClaimer

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var appSetup: AppShortcutSetup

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
            when {
                !claimer.claim(this@ConfigureActivity, appWidgetId) -> showQuickPick(appWidgetId)
                appSetup.needsApp(this@ConfigureActivity, appWidgetId, pickApp) ->
                    showAppPicker { app ->
                        appSetup.saveApp(this@ConfigureActivity, appWidgetId, app.app)
                        done(appWidgetId)
                    }
                else -> done(appWidgetId)
            }
        }
    }

    private fun showQuickPick(appWidgetId: Int) {
        setContent {
            val settings by settingsRepository.settings.collectAsState(AppSettings())
            SettingsTheme(settings) {
                QuickPickScreen(QuickPick.OPTIONS) { option ->
                    if (appSetup.isAppShortcut(this@ConfigureActivity, appWidgetId)) {
                        showAppPicker { app ->
                            claimer.saveChoice(
                                this@ConfigureActivity,
                                appWidgetId,
                                option.choice,
                                app.app
                            )
                            done(appWidgetId)
                        }
                    } else {
                        lifecycleScope.launch {
                            claimer.saveChoice(this@ConfigureActivity, appWidgetId, option.choice)
                            done(appWidgetId)
                        }
                    }
                }
            }
        }
    }

    /** The app step of an app shortcut (W3c): a tap saves through [onPick]. */
    private fun showAppPicker(onPick: suspend (LauncherApp) -> Unit) {
        setContent {
            val settings by settingsRepository.settings.collectAsState(AppSettings())
            SettingsTheme(settings) {
                AppPickerScreen { app -> lifecycleScope.launch { onPick(app) } }
            }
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
