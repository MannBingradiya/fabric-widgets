package com.widgets.widgetsapp.feature.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.AppearanceMode
import com.widgets.widgetsapp.core.data.settings.TemperatureUnit
import com.widgets.widgetsapp.core.data.settings.ThemeMaterial
import com.widgets.widgetsapp.core.data.weather.WeatherPlaceState
import com.widgets.widgetsapp.feature.R
import timber.log.Timber

/** Settings tab: connects [SettingsScreen] to [SettingsViewModel]. */
@Composable
fun SettingsRoute(
    onLicences: () -> Unit,
    modifier: Modifier = Modifier,
    onPro: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsState()
    val notice by viewModel.notice.collectAsState()
    val place by viewModel.place.collectAsState()
    val context = LocalContext.current
    var access by remember { mutableStateOf(locationAccess(context, place.asked)) }
    var rationale by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        access = locationAccess(context, asked = true)
        viewModel.permissionResult(granted)
    }
    // 04 §3: returning from system settings rechecks the permission.
    LifecycleResumeEffect(place.asked) {
        access = locationAccess(context, place.asked)
        viewModel.recheck(access == LocationAccess.GRANTED)
        onPauseOrDispose { }
    }
    if (rationale) {
        LocationRationale(
            onContinue = {
                rationale = false
                viewModel.permissionAsked()
                launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            },
            onCancel = { rationale = false }
        )
    }
    SettingsScreen(
        settings = settings,
        notice = notice,
        actions = SettingsActions(
            material = viewModel::setMaterial,
            appearance = viewModel::setAppearance,
            unit = viewModel::setUnit,
            city = viewModel::setDefaultCity,
            clearCache = viewModel::clearCache,
            licences = onLicences,
            pro = onPro,
            location = { on ->
                when {
                    !on -> viewModel.stopDeviceLocation()
                    access == LocationAccess.GRANTED -> viewModel.useDeviceLocation()
                    access == LocationAccess.BLOCKED -> openAppSettings(context)
                    else -> rationale = true
                }
            },
            openSettings = { openAppSettings(context) }
        ),
        modifier = modifier,
        place = place,
        access = access
    )
}

/** User actions on the Settings screen. */
data class SettingsActions(
    val material: (ThemeMaterial) -> Unit,
    val appearance: (AppearanceMode) -> Unit,
    val unit: (TemperatureUnit) -> Unit,
    val city: (String) -> Unit,
    val clearCache: () -> Unit,
    val licences: () -> Unit,
    /** "Use my location" switched on or off. */
    val location: (Boolean) -> Unit = {},
    val openSettings: () -> Unit = {},
    /** Opens the Paywall (#160). */
    val pro: () -> Unit = {}
)

/** Settings (04 §2), laid out after the prototype's Settings sheet. Stateless. */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    notice: SettingsNotice?,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    place: WeatherPlaceState = WeatherPlaceState(),
    access: LocationAccess = LocationAccess.ASK
) {
    LaunchedEffect(Unit) { Timber.d("settings shown") }
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(
            stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall
        )

        ThemeSection(settings, actions)
        WeatherSection(settings, notice, actions)
        LocationSection(place, access, notice, actions)

        Section(stringResource(R.string.settings_pro))
        TextButton(onClick = actions.pro) { Text(stringResource(R.string.settings_pro_open)) }

        Section(stringResource(R.string.settings_data))
        OutlinedButton(onClick = actions.clearCache) {
            Text(stringResource(R.string.settings_clear_cache))
        }
        if (notice == SettingsNotice.CACHE_CLEARED) {
            Muted(stringResource(R.string.settings_cache_cleared))
        }

        Section(stringResource(R.string.settings_privacy))
        Muted(stringResource(R.string.settings_privacy_status))
        TextButton(onClick = actions.licences) { Text(stringResource(R.string.settings_licences)) }

        Section(stringResource(R.string.settings_about))
        Muted(stringResource(R.string.settings_about_body, appVersion()))
    }
}

@Composable
private fun ThemeSection(settings: AppSettings, actions: SettingsActions) {
    Section(stringResource(R.string.settings_theme))
    Label(stringResource(R.string.settings_material))
    Choices(ThemeMaterial.entries, settings.material, ::materialLabel, actions.material)
    Label(stringResource(R.string.settings_appearance))
    Choices(AppearanceMode.entries, settings.appearance, ::appearanceLabel, actions.appearance)
}

@Composable
private fun WeatherSection(
    settings: AppSettings,
    notice: SettingsNotice?,
    actions: SettingsActions
) {
    Section(stringResource(R.string.settings_weather))
    Label(stringResource(R.string.settings_unit))
    Choices(TemperatureUnit.entries, settings.unit, ::unitLabel, actions.unit)
    CityField(settings.defaultCity, actions.city)
    if (notice == SettingsNotice.CITY_SAVED) Muted(stringResource(R.string.settings_city_saved))
    if (notice == SettingsNotice.CITY_NOT_FOUND) {
        Muted(stringResource(R.string.settings_city_not_found))
    }
    if (notice == SettingsNotice.CITY_LOOKUP_FAILED) {
        Muted(stringResource(R.string.settings_city_lookup_failed))
    }
}

@Composable
private fun CityField(saved: String, onSave: (String) -> Unit) {
    var text by rememberSaveable(saved) { mutableStateOf(saved) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        label = { Text(stringResource(R.string.settings_city)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSave(text) })
    )
    TextButton(onClick = { onSave(text) }) { Text(stringResource(R.string.settings_city_save)) }
}

private fun materialLabel(material: ThemeMaterial): Int = when (material) {
    ThemeMaterial.LINEN -> R.string.settings_material_linen
    ThemeMaterial.DENIM -> R.string.settings_material_denim
}

private fun unitLabel(unit: TemperatureUnit): Int = when (unit) {
    TemperatureUnit.CELSIUS -> R.string.settings_unit_celsius
    TemperatureUnit.FAHRENHEIT -> R.string.settings_unit_fahrenheit
}

private fun appearanceLabel(mode: AppearanceMode): Int = when (mode) {
    AppearanceMode.LIGHT -> R.string.settings_appearance_light
    AppearanceMode.DARK -> R.string.settings_appearance_dark
    AppearanceMode.SYSTEM -> R.string.settings_appearance_system
}

@Composable
private fun appVersion(): String {
    val context = LocalContext.current
    return context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
}
