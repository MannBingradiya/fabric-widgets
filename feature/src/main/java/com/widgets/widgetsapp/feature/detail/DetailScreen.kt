package com.widgets.widgetsapp.feature.detail

import android.graphics.Bitmap
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.widgets.widgetsapp.core.fabric.color.Material
import com.widgets.widgetsapp.core.fabric.engine.StitchStyle
import com.widgets.widgetsapp.feature.R
import com.widgets.widgetsapp.widgets.preview.PreviewFrame

/** Side of the preview square in dp (a 2x2 widget is about 146 dp). */
const val PREVIEW_DP = 180f

/** Detail tab: connects [DetailScreen] to [DetailViewModel]. */
@Composable
fun DetailRoute(modifier: Modifier = Modifier, viewModel: DetailViewModel = hiltViewModel()) {
    val density = LocalDensity.current.density
    val dpi = LocalResources.current.displayMetrics.densityDpi
    // The widget's SYSTEM appearance follows the phone, not the app theme, so the preview does too.
    val night = isSystemInDarkTheme()
    LaunchedEffect(density, dpi, night) {
        viewModel.setFrame(PreviewFrame(PREVIEW_DP, density, dpi, night))
    }
    val state by viewModel.state.collectAsState()
    val preview by viewModel.preview.collectAsState()
    val baking by viewModel.baking.collectAsState()
    val notice by viewModel.notice.collectAsState()
    DetailScreen(
        state = state,
        preview = preview,
        baking = baking,
        notice = notice,
        actions = DetailActions(
            material = viewModel::setMaterial,
            preset = viewModel::setPreset,
            appearance = viewModel::setAppearance,
            stitch = viewModel::setStitch,
            step = viewModel::step,
            reset = viewModel::reset,
            savePreset = viewModel::savePreset,
            addToHome = viewModel::addToHome
        ),
        modifier = modifier
    )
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
    val addToHome: () -> Unit
)

/** Detail/Customise (04 §2), laid out after the prototype's Customize tab. Stateless. */
@Composable
fun DetailScreen(
    state: CustomiseState,
    preview: Bitmap?,
    baking: Boolean,
    notice: DetailNotice?,
    actions: DetailActions,
    modifier: Modifier = Modifier
) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.detail_title), style = MaterialTheme.typography.headlineSmall)
        PreviewCard(preview, baking, PREVIEW_DP)
        LookSection(state, actions)
        KnobSection(state, actions)
        Heading(stringResource(R.string.detail_stitch))
        Chips(StitchStyle.entries, state.stitch, {
            stringResource(stitchLabel(it))
        }, actions.stitch)
        OutlinedButton(actions.savePreset, Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Text(stringResource(R.string.detail_save_preset))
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
    DetailNotice.SAVE_LOCKED -> R.string.detail_save_locked
}
