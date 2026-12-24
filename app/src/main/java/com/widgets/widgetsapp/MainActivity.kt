package com.widgets.widgetsapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.SettingsRepository
import com.widgets.widgetsapp.feature.detail.DetailRoute
import com.widgets.widgetsapp.feature.shell.AppShell
import com.widgets.widgetsapp.feature.theme.SettingsTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import timber.log.Timber

/**
 * Entry screen: the app shell (bottom navigation, Settings, Licences) themed from the stored
 * settings. The Home tab shows Detail/Customise for `clock-an0` until Home and Explore (U1c).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Timber.i("MainActivity created restored=%b", savedInstanceState != null)
        enableEdgeToEdge()
        setContent {
            val settings by settingsRepository.settings.collectAsState(AppSettings())
            SettingsTheme(settings) {
                AppShell(home = { padding -> DetailRoute(Modifier.padding(padding)) })
            }
        }
    }
}
