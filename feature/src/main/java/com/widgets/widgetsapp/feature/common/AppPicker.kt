package com.widgets.widgetsapp.feature.common

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.widgets.widgetsapp.feature.R
import com.widgets.widgetsapp.widgets.shortcut.InstalledApps
import com.widgets.widgetsapp.widgets.shortcut.LauncherApp
import com.widgets.widgetsapp.widgets.shortcut.SystemInstalledApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val ICON_DP = 40.dp

/** The launcher apps by name; a tap picks one. Apps and icons load off the main thread. */
@Composable
fun AppPickerList(
    onPick: (LauncherApp) -> Unit,
    modifier: Modifier = Modifier,
    apps: InstalledApps = SystemInstalledApps
) {
    val context = LocalContext.current
    val list by produceState<List<LauncherApp>?>(null, apps) {
        value = withContext(Dispatchers.IO) { apps.launcherApps(context) }
    }
    val loaded = list
    when {
        loaded == null -> Text(stringResource(R.string.app_picker_loading), modifier.padding(16.dp))
        loaded.isEmpty() -> Text(stringResource(R.string.app_picker_empty), modifier.padding(16.dp))
        else -> LazyColumn(modifier) {
            items(loaded, key = { it.app.packageName + "/" + it.app.activityName }) { app ->
                AppRow(app, apps) { onPick(app) }
            }
        }
    }
}

@Composable
private fun AppRow(app: LauncherApp, apps: InstalledApps, onClick: () -> Unit) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { ICON_DP.roundToPx() }
    val icon by produceState<ImageBitmap?>(null, app) {
        value = withContext(Dispatchers.IO) { apps.icon(context, app.app)?.let { draw(it, px) } }
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(ICON_DP)) {
            icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(ICON_DP)) }
        }
        Text(app.label, Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

/** [AppPickerList] in a dialog with a title and a cancel button. */
@Composable
fun AppPickerDialog(onPick: (LauncherApp) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(vertical = 16.dp)) {
                Text(
                    stringResource(R.string.app_picker_title),
                    Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.titleLarge
                )
                AppPickerList(onPick, Modifier.weight(1f, fill = false).padding(top = 8.dp))
                TextButton(onDismiss, Modifier.align(Alignment.End).padding(end = 8.dp)) {
                    Text(stringResource(R.string.app_picker_cancel))
                }
            }
        }
    }
}

private fun draw(drawable: Drawable, px: Int): ImageBitmap {
    val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    drawable.setBounds(0, 0, px, px)
    drawable.draw(Canvas(bitmap))
    return bitmap.asImageBitmap()
}
