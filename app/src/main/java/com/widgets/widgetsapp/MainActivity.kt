package com.widgets.widgetsapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.SettingsRepository
import com.widgets.widgetsapp.core.data.weather.WeatherPlaceRepository
import com.widgets.widgetsapp.core.data.weather.refreshOnStart
import com.widgets.widgetsapp.feature.shell.AppShell
import com.widgets.widgetsapp.feature.theme.SettingsTheme
import com.widgets.widgetsapp.widgets.weather.WeatherRefresher
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Entry screen: the app shell (Home, Explore, Favourites, Settings, with Detail and Licences on
 * top) themed from the stored settings.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var weatherPlaces: WeatherPlaceRepository

    @Inject
    lateinit var weatherRefresher: WeatherRefresher

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Timber.i("MainActivity created restored=%b", savedInstanceState != null)
        enableEdgeToEdge()
        setContent {
            val settings by settingsRepository.settings.collectAsState(AppSettings())
            SettingsTheme(settings) {
                AppShell()
            }
        }
    }

    /**
     * #152 (user decision): with "Use my location" on, each return to the app takes one coarse fix
     * for the weather worker. Foreground only; there is no background location.
     */
    override fun onStart() {
        super.onStart()
        lifecycleScope.launch {
            weatherPlaces.refreshOnStart()
            weatherRefresher.refresh() // queued only when weather widgets exist
        }
    }
}
