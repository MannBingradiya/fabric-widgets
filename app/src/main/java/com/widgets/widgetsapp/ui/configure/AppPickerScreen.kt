package com.widgets.widgetsapp.ui.configure

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.widgets.widgetsapp.R
import com.widgets.widgetsapp.feature.common.AppPickerList
import com.widgets.widgetsapp.feature.common.readableWidth
import com.widgets.widgetsapp.widgets.shortcut.LauncherApp

/** The app step of set-up for an app shortcut (W3c): a tap picks the app. Insets from Scaffold. */
@Composable
fun AppPickerScreen(onPick: (LauncherApp) -> Unit) {
    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        Column(modifier = Modifier.padding(padding).centredReadable().padding(top = 16.dp)) {
            Text(
                text = stringResource(R.string.app_pick_title),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.titleLarge
            )
            AppPickerList(onPick, Modifier.padding(top = 8.dp))
        }
    }
}

/**
 * Fills the window and centres a column no wider than the readable width (tablets, split-screen).
 */
internal fun Modifier.centredReadable(): Modifier =
    fillMaxSize().wrapContentWidth(Alignment.CenterHorizontally).readableWidth()
