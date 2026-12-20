package com.widgets.widgetsapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.widgets.widgetsapp.ui.debug.PinDebugScreen
import com.widgets.widgetsapp.ui.theme.WidgetsAppTheme
import com.widgets.widgetsapp.widgets.pin.PinRequester
import com.widgets.widgetsapp.widgets.pin.PinResult
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

/** Entry screen. Until the real screens (v0.9) it shows the P1 debug screen. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var pinRequester: PinRequester

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WidgetsAppTheme {
                val scope = rememberCoroutineScope()
                var status by remember { mutableStateOf<String?>(null) }
                PinDebugScreen(status) { choice ->
                    scope.launch {
                        status = getString(
                            when (pinRequester.request(choice)) {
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
}
