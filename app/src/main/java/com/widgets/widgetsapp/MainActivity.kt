package com.widgets.widgetsapp

import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.widgets.widgetsapp.ui.debug.DebugScreen
import com.widgets.widgetsapp.ui.debug.PREVIEW_DP
import com.widgets.widgetsapp.ui.theme.WidgetsAppTheme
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

/** Entry screen. Until the real screens (v0.9) it shows the v0.5 debug screen. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var pinRequester: PinRequester

    @Inject
    lateinit var previewRenderer: PreviewRenderer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WidgetsAppTheme {
                val scope = rememberCoroutineScope()
                var selection by remember { mutableStateOf(SliceSelection()) }
                var preview by remember { mutableStateOf<Bitmap?>(null) }
                var status by rememberSaveable { mutableStateOf<String?>(null) }
                val metrics = LocalContext.current.resources.displayMetrics
                val night = LocalConfiguration.current.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
                LaunchedEffect(selection, night) {
                    val frame = PreviewFrame(PREVIEW_DP, metrics.density, metrics.densityDpi, night)
                    while (true) {
                        preview =
                            previewRenderer.render(selection.toChoice(), frame, LocalTime.now())
                        delay(PREVIEW_REFRESH_MS)
                    }
                }
                DebugScreen(selection, preview, status, onChange = { selection = it }) {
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
        }
    }

    private companion object {
        /** The preview hands follow the clock; once every 30 s is enough for a minute hand. */
        const val PREVIEW_REFRESH_MS = 30_000L
    }
}
