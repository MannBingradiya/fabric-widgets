package com.widgets.widgetsapp.spike.pin

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import timber.log.Timber

/**
 * Spike S8 (debug only): sample screen for API 36 edge-to-edge and predictive back. The list draws
 * behind the system bars and pads its content with `safeDrawing`; a detail screen closes with
 * `BackHandler`; on the list, back goes to the system (predictive back-to-home).
 */
class S8SampleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Timber.i(
            "S8 sample started on API %d, targetSdk %d",
            Build.VERSION.SDK_INT,
            applicationInfo.targetSdkVersion
        )
        setContent { MaterialTheme { Sample() } }
    }

    @Composable
    private fun Sample() {
        var screen by remember { mutableStateOf(S8Screen.LIST) }
        var row by remember { mutableIntStateOf(0) }
        BackHandler(enabled = S8Back.intercepts(screen)) {
            screen = S8Back.target(screen) ?: screen
        }
        InsetsLog("S8 sample")
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.tertiaryContainer
        ) {
            when (screen) {
                S8Screen.LIST -> LazyColumn(
                    contentPadding = WindowInsets.safeDrawing.asPaddingValues()
                ) {
                    items(ROWS) { i ->
                        Text(
                            text = "Row $i (tap for detail)",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    Timber.d("S8 open detail %d", i)
                                    row = i
                                    screen = S8Screen.DETAIL
                                }
                                .padding(16.dp)
                        )
                    }
                }
                S8Screen.DETAIL -> Column(
                    Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp)
                ) {
                    Text("Detail $row", style = MaterialTheme.typography.headlineMedium)
                    Text("Back closes this detail (BackHandler). Back on the list goes home.")
                }
            }
        }
    }

    private companion object {
        const val ROWS = 40
    }
}

/** Logs the `safeDrawing` insets in px once per screen, to compare with the system bar sizes. */
@Composable
fun InsetsLog(tag: String) {
    val density = LocalDensity.current
    val insets = WindowInsets.safeDrawing
    val top = insets.getTop(density)
    val bottom = insets.getBottom(density)
    val left = insets.getLeft(density, LayoutDirection.Ltr)
    val right = insets.getRight(density, LayoutDirection.Ltr)
    LaunchedEffect(top, bottom, left, right) {
        Timber.i(
            "%s insets safeDrawing px: top=%d bottom=%d left=%d right=%d",
            tag,
            top,
            bottom,
            left,
            right
        )
    }
}
