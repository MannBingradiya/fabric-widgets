package com.widgets.widgetsapp.pin

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.widgets.widgetsapp.ui.configure.QuickPickScreen
import com.widgets.widgetsapp.ui.theme.WidgetsAppTheme
import com.widgets.widgetsapp.widgets.pin.PinClaimer
import com.widgets.widgetsapp.widgets.pin.QuickPick
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Pin flow steps 4 to 7 (01 §5). Started by the launcher (or by tapping a widget that is not set
 * up). Claims the pending placement; without one, shows the quick-pick. Starts with
 * `RESULT_CANCELED`, so leaving with back cancels the placement. Edge-to-edge with system back
 * only (S8): no orientation lock, no back override.
 */
@AndroidEntryPoint
class ConfigureActivity : ComponentActivity() {
    @Inject
    lateinit var claimer: PinClaimer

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
        lifecycleScope.launch {
            if (claimer.claim(this@ConfigureActivity, appWidgetId)) {
                done(appWidgetId)
            } else {
                showQuickPick(appWidgetId)
            }
        }
    }

    private fun showQuickPick(appWidgetId: Int) {
        setContent {
            WidgetsAppTheme {
                QuickPickScreen(QuickPick.OPTIONS) { option ->
                    lifecycleScope.launch {
                        claimer.saveChoice(this@ConfigureActivity, appWidgetId, option.choice)
                        done(appWidgetId)
                    }
                }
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
