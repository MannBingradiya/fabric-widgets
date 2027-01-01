package com.widgets.widgetsapp.feature.settings

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.widgets.widgetsapp.core.data.weather.WeatherPlaceState
import com.widgets.widgetsapp.feature.R
import timber.log.Timber

/** The rationale sheet shown before the system permission dialog (04 §3). */
@Composable
internal fun LocationRationale(onContinue: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.location_rationale_title)) },
        text = { Text(stringResource(R.string.location_rationale_body)) },
        confirmButton = {
            TextButton(onClick = onContinue) {
                Text(stringResource(R.string.location_rationale_continue))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.location_rationale_cancel))
            }
        }
    )
}

internal fun locationAccess(context: Context, asked: Boolean): LocationAccess {
    val permission = Manifest.permission.ACCESS_COARSE_LOCATION
    val granted = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    val rationale = context.findActivity()?.shouldShowRequestPermissionRationale(permission) == true
    return LocationAccess.of(granted, asked, rationale)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal fun openAppSettings(context: Context) {
    Timber.i("open app settings for location")
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

/** "Use my location" (04 §3): the switch, its status, and a way out of a blocked permission. */
@Composable
internal fun LocationSection(
    place: WeatherPlaceState,
    access: LocationAccess,
    notice: SettingsNotice?,
    actions: SettingsActions
) {
    Label(stringResource(R.string.settings_location))
    // The whole row is the switch, so TalkBack reads its label with the state (T1b, #162).
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(place.useDevice, role = Role.Switch, onValueChange = actions.location),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(R.string.settings_location_use))
        Switch(checked = place.useDevice, onCheckedChange = null)
    }
    val status = when {
        place.useDevice && place.deviceFound -> R.string.settings_location_on
        place.useDevice -> R.string.settings_location_waiting
        access == LocationAccess.BLOCKED -> R.string.settings_location_blocked
        notice == SettingsNotice.LOCATION_DENIED -> R.string.settings_location_denied
        else -> R.string.settings_location_status
    }
    Muted(stringResource(status))
    if (access == LocationAccess.BLOCKED && !place.useDevice) {
        OutlinedButton(onClick = actions.openSettings) {
            Text(stringResource(R.string.settings_location_open_settings))
        }
    }
}
