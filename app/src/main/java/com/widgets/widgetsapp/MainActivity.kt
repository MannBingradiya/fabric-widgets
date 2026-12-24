package com.widgets.widgetsapp

import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.SettingsRepository
import com.widgets.widgetsapp.feature.shell.AppShell
import com.widgets.widgetsapp.feature.theme.SettingsTheme
import com.widgets.widgetsapp.feature.theme.isDark
import com.widgets.widgetsapp.ui.debug.DebugScreen
import com.widgets.widgetsapp.ui.debug.PREVIEW_DP
import com.widgets.widgetsapp.widgets.pin.PinRequester
import com.widgets.widgetsapp.widgets.pin.PinResult
import com.widgets.widgetsapp.widgets.preview.PreviewFrame
import com.widgets.widgetsapp.widgets.preview.PreviewRenderer
import com.widgets.widgetsapp.widgets.preview.SliceSelection
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Entry screen: the app shell (bottom navigation, Settings, Licences) themed from the stored
 * settings. The Home tab shows the v0.5 debug screen until Detail/Customise replaces it (U1b).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var pinRequester: PinRequester

    @Inject
    lateinit var previewRenderer: PreviewRenderer

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by settingsRepository.settings.collectAsState(AppSettings())
            val dark = isDark(settings, isSystemInDarkTheme())
            SettingsTheme(settings) {
                AppShell(home = { padding -> DebugHome(padding, dark) })
            }
        }
    }

    @Composable
    private fun DebugHome(padding: PaddingValues, night: Boolean) {
        val scope = rememberCoroutineScope()
        var selection by remember { mutableStateOf(SliceSelection()) }
        var preview by remember { mutableStateOf<Bitmap?>(null) }
        var status by rememberSaveable { mutableStateOf<String?>(null) }
        val metrics = LocalContext.current.resources.displayMetrics
        LaunchedEffect(selection, night) {
            val frame = PreviewFrame(PREVIEW_DP, metrics.density, metrics.densityDpi, night)
            while (true) {
                preview = previewRenderer.render(selection.toChoice(), frame, LocalTime.now())
                delay(PREVIEW_REFRESH_MS)
            }
        }
        DebugScreen(
            selection,
            preview,
            status,
            onChange = { selection = it },
            modifier = Modifier.padding(padding)
        ) {
            scope.launch {
                status = getString(
                    when (pinRequester.request(selection.toChoice())) {
                        PinResult.REQUESTED -> R.string.pin_requested
                        PinResult.UNSUPPORTED -> R.string.pin_unsupported
                        PinResult.REFUSED -> R.string.pin_refused
                    }
                )
            }
        }
    }

    private companion object {
        /** The preview hands follow the clock; once every 30 s is enough for a minute hand. */
        const val PREVIEW_REFRESH_MS = 30_000L
    }
}
