package com.widgets.widgetsapp.feature.licences

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.widgets.widgetsapp.feature.R
import timber.log.Timber

/** Licences (04 §2): texture and library notices from [LicenceList]. */
@Composable
fun LicencesScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    LaunchedEffect(Unit) {
        Timber.d(
            "licences shown: %d assets, %d fonts, %d libraries, %d data",
            LicenceList.ASSETS.size,
            LicenceList.FONTS.size,
            LicenceList.LIBRARIES.size,
            LicenceList.DATA.size
        )
    }
    LazyColumn(modifier.padding(horizontal = 16.dp)) {
        item {
            TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
            Text(
                stringResource(R.string.licences_title),
                style = MaterialTheme.typography.headlineSmall
            )
        }
        item { Heading(stringResource(R.string.licences_assets)) }
        items(LicenceList.ASSETS) { Entry(it) }
        item { Heading(stringResource(R.string.licences_fonts)) }
        items(LicenceList.FONTS) { Entry(it) }
        item { Heading(stringResource(R.string.licences_libraries)) }
        items(LicenceList.LIBRARIES) { Entry(it) }
        item { Heading(stringResource(R.string.licences_data)) }
        items(LicenceList.DATA) { Entry(it) }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        Modifier.padding(top = 24.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleMedium
    )
}

@Composable
private fun Entry(entry: LicenceEntry) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Text(entry.name, style = MaterialTheme.typography.bodyLarge)
        Text(
            "${entry.author} · ${entry.licence}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
