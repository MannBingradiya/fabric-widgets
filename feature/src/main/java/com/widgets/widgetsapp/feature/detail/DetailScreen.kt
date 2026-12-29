package com.widgets.widgetsapp.feature.detail

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.widgets.widgetsapp.core.fabric.color.Material
import com.widgets.widgetsapp.core.fabric.engine.StitchStyle
import com.widgets.widgetsapp.feature.R
import com.widgets.widgetsapp.feature.common.AppPickerDialog
import com.widgets.widgetsapp.feature.common.EmptyState
import com.widgets.widgetsapp.feature.common.FavouriteButton
import com.widgets.widgetsapp.feature.common.previewFrame
import com.widgets.widgetsapp.widgets.registry.EntitlementPolicy
import com.widgets.widgetsapp.widgets.shortcut.LauncherApp

/** Side of the preview square in dp (a 2x2 widget is about 146 dp). */
const val PREVIEW_DP = 180f

/** Registry `dataSource` of the weather definitions: their Detail shows the MET credit. */
const val WEATHER_DATA = "weather"

/**
 * Detail route: connects [DetailScreen] to [DetailViewModel]; [onBack] leaves the screen and
 * [onPaywall] opens the Paywall when a Pro gate asks for it (#160).
 */
@Composable
fun DetailRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onPaywall: () -> Unit = {},
    viewModel: DetailViewModel = hiltViewModel()
) {
    val definition = viewModel.definition
    if (definition == null) {
        NotAvailable(onBack, modifier)
        return
    }
    val frame = previewFrame(PREVIEW_DP)
    LaunchedEffect(frame) { viewModel.setFrame(frame) }
    val state by viewModel.state.collectAsState()
    val preview by viewModel.preview.collectAsState()
    val baking by viewModel.baking.collectAsState()
    val notice by viewModel.notice.collectAsState()
    val favourite by viewModel.favourite.collectAsState()
    val app by viewModel.app.collectAsState()
    val paywall by viewModel.paywall.collectAsState()
    val naming by viewModel.naming.collectAsState()
    val pro by viewModel.pro.collectAsState()
    LaunchedEffect(paywall) {
        if (paywall) {
            viewModel.paywallShown()
            onPaywall()
        }
    }
    if (naming) {
        val fallback = stringResource(R.string.detail_preset_default_name, presetName(state))
        SavePresetDialog(fallback, { viewModel.confirmSave(it, fallback) }, viewModel::cancelSave)
    }
    DetailScreen(
        title = definition.name,
        state = state,
        preview = preview,
        baking = baking,
        notice = notice,
        favourite = favourite,
        app = if (viewModel.needsApp) AppRow(app?.label) else null,
        credit = definition.dataSource == WEATHER_DATA,
        pro = EntitlementPolicy.isPro(pro),
        actions = DetailActions(
            material = viewModel::setMaterial,
            preset = viewModel::setPreset,
            appearance = viewModel::setAppearance,
            stitch = viewModel::setStitch,
            step = viewModel::step,
            reset = viewModel::reset,
            savePreset = viewModel::savePreset,
            addToHome = viewModel::addToHome,
            back = onBack,
            favourite = viewModel::toggleFavourite,
            app = viewModel::setApp
        ),
        modifier = modifier
    )
}

/** An id the registry does not know (an old link): say so and offer the way back. */
@Composable
private fun NotAvailable(onBack: () -> Unit, modifier: Modifier) {
    Column(modifier.padding(16.dp)) {
        TextButton(onBack) { Text(stringResource(R.string.back)) }
        EmptyState(
            stringResource(R.string.detail_missing_title),
            stringResource(R.string.detail_missing_body)
        )
    }
}

/** User actions on the Detail screen. */
data class DetailActions(
    val material: (Material) -> Unit,
    val preset: (String) -> Unit,
    val appearance: (String) -> Unit,
    val stitch: (StitchStyle) -> Unit,
    val step: (FabricKnob, Boolean) -> Unit,
    val reset: () -> Unit,
    val savePreset: () -> Unit,
    val addToHome: () -> Unit,
    val back: () -> Unit,
    val favourite: () -> Unit,
    val app: (LauncherApp) -> Unit = {}
)

/** The app row of an `app_shortcut`: the chosen app's name, or null before one is chosen. */
data class AppRow(val label: String?)

/** Detail/Customise (04 §2), laid out after the prototype's Customize tab. Stateless. */
@Composable
fun DetailScreen(
    title: String,
    state: CustomiseState,
    preview: Bitmap?,
    baking: Boolean,
    notice: DetailNotice?,
    favourite: Boolean,
    actions: DetailActions,
    modifier: Modifier = Modifier,
    app: AppRow? = null,
    credit: Boolean = false,
    pro: Boolean = false
) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(actions.back) { Text(stringResource(R.string.back)) }
            Spacer(Modifier.weight(1f))
            FavouriteButton(title, favourite, actions.favourite)
        }
        Text(title, style = MaterialTheme.typography.headlineSmall)
        PreviewCard(preview, baking, PREVIEW_DP)
        if (credit) {
            // MET Norway's terms ask for credit where its data is shown (#154, user decision).
            Text(
                stringResource(R.string.detail_weather_credit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        app?.let { AppSection(it, actions.app) }
        LookSection(state, actions)
        KnobSection(state, actions)
        Heading(stringResource(R.string.detail_stitch))
        Chips(StitchStyle.entries, state.stitch, {
            stringResource(stitchLabel(it))
        }, actions.stitch)
        OutlinedButton(actions.savePreset, Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Text(stringResource(if (pro) R.string.detail_save else R.string.detail_save_preset))
        }
        Button(actions.addToHome, Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(stringResource(R.string.detail_add))
        }
        notice?.let {
            Text(
                stringResource(noticeText(it)),
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AppSection(row: AppRow, onPick: (LauncherApp) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    Heading(stringResource(R.string.detail_app))
    OutlinedButton({ picking = true }, Modifier.fillMaxWidth()) {
        Text(row.label ?: stringResource(R.string.detail_app_choose))
    }
    if (picking) {
        AppPickerDialog(
            onPick = {
                picking = false
                onPick(it)
            },
            onDismiss = { picking = false }
        )
    }
}

@Composable
private fun LookSection(state: CustomiseState, actions: DetailActions) {
    Heading(stringResource(R.string.detail_material))
    Segmented(Material.entries, state.material, {
        stringResource(materialLabel(it))
    }, actions.material)
    Heading(stringResource(R.string.detail_appearance))
    Segmented(CustomiseState.APPEARANCES, state.appearance, {
        stringResource(appearanceLabel(it))
    }, actions.appearance)
    Heading(stringResource(R.string.detail_preset))
    val pro = state.presets.filterNot { it.free }.map { it.key }.toSet()
    Chips(state.presets.map { it.key }, state.presetKey, { key ->
        val name = state.presets.first { it.key == key }.name
        if (key in pro) stringResource(R.string.detail_pro_label, name) else name
    }, actions.preset)
}

@Composable
private fun KnobSection(state: CustomiseState, actions: DetailActions) {
    Column(Modifier.padding(top = 8.dp)) {
        FabricKnob.entries.forEach { knob ->
            Stepper(
                label = stringResource(knobLabel(knob)),
                value = knobText(knob, state.value(knob)),
                canDecrease = state.canStep(knob, up = false),
                canIncrease = state.canStep(knob, up = true)
            ) { up -> actions.step(knob, up) }
        }
        TextButton(actions.reset, enabled = !state.isDefault) {
            Text(stringResource(R.string.detail_reset))
        }
    }
}

private fun materialLabel(material: Material) = when (material) {
    Material.LINEN -> R.string.settings_material_linen
    Material.DENIM -> R.string.settings_material_denim
}

private fun appearanceLabel(appearance: String) = when (appearance) {
    "LIGHT" -> R.string.detail_light
    "DARK" -> R.string.detail_dark
    else -> R.string.detail_system
}

private fun knobLabel(knob: FabricKnob) = when (knob) {
    FabricKnob.SHADE -> R.string.detail_shade
    FabricKnob.TEXTURE -> R.string.detail_texture
    FabricKnob.WEAVE -> R.string.detail_weave
    FabricKnob.ZOOM -> R.string.detail_zoom
}

private fun stitchLabel(stitch: StitchStyle) = when (stitch) {
    StitchStyle.RUNNING -> R.string.detail_stitch_running
    StitchStyle.TOPSTITCH -> R.string.detail_stitch_topstitch
    StitchStyle.BLANKET -> R.string.detail_stitch_blanket
    StitchStyle.NONE -> R.string.detail_stitch_none
}

private fun noticeText(notice: DetailNotice) = when (notice) {
    DetailNotice.PIN_REQUESTED -> R.string.detail_pin_requested
    DetailNotice.PIN_UNSUPPORTED -> R.string.detail_pin_unsupported
    DetailNotice.PIN_REFUSED -> R.string.detail_pin_refused
    DetailNotice.PRESET_SAVED -> R.string.detail_preset_saved
    DetailNotice.APP_NEEDED -> R.string.detail_app_needed
}
