package com.widgets.widgetsapp.feature.detail

import com.widgets.widgetsapp.core.data.config.FabricRanges
import com.widgets.widgetsapp.core.fabric.color.ColorResolver
import com.widgets.widgetsapp.core.fabric.color.FabricPreset
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import com.widgets.widgetsapp.core.fabric.color.Material
import com.widgets.widgetsapp.core.fabric.engine.FabricParams
import com.widgets.widgetsapp.core.fabric.engine.StitchStyle
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import kotlin.math.roundToInt

/**
 * The fabric values the −/+ buttons change (STYLE_GUIDE: buttons, no sliders). Ranges are the
 * stored-config ranges (`FabricRanges`, `ColorResolver.MAX_SHADE`), so a saved value is never
 * clamped on read. The zoom step is the prototype's (0.15).
 */
enum class FabricKnob(
    val step: Float,
    val range: ClosedFloatingPointRange<Float>,
    val default: Float
) {
    SHADE(SHADE_STEP, -ColorResolver.MAX_SHADE.toFloat()..ColorResolver.MAX_SHADE.toFloat(), 0f),
    TEXTURE(FINE_STEP, range("textureIntensity"), FabricParams.TEXTURE_DEFAULT),
    WEAVE(FINE_STEP, range("weaveScale"), FabricParams.WEAVE_DEFAULT),
    ZOOM(ZOOM_STEP, range("zoom"), FabricParams.ZOOM_DEFAULT)
}

private const val SHADE_STEP = 5f
private const val FINE_STEP = 0.05f
private const val ZOOM_STEP = 0.15f

private fun range(key: String): ClosedFloatingPointRange<Float> {
    val r = checkNotNull(FabricRanges.RANGES[key]) { "no range for $key" }
    return r.start.toFloat()..r.endInclusive.toFloat()
}

/**
 * What the Detail/Customise screen has picked for `clock-an0` (04 §2). Changing the material picks
 * that material's first preset. Pro presets stay selectable for the preview; placing one is gated
 * (#160).
 */
data class CustomiseState(
    val material: Material = Material.LINEN,
    val presetKey: String = FabricChoice.DEFAULT_PRESET,
    val appearance: String = FabricChoice.SYSTEM,
    val knobs: Map<FabricKnob, Float> = FabricKnob.entries.associateWith { it.default },
    val stitch: StitchStyle = StitchStyle.RUNNING
) {
    val presets: List<FabricPreset> get() = FabricPresets.forMaterial(material)

    fun value(knob: FabricKnob): Float = knobs[knob] ?: knob.default

    fun canStep(knob: FabricKnob, up: Boolean): Boolean =
        if (up) value(knob) < knob.range.endInclusive else value(knob) > knob.range.start

    /** One step up or down, clamped to the range and rounded to hundredths (no float drift). */
    fun step(knob: FabricKnob, up: Boolean): CustomiseState {
        val raw = value(knob) + if (up) knob.step else -knob.step
        val next = ((raw * HUNDRED).roundToInt() / HUNDRED).coerceIn(knob.range)
        return copy(knobs = knobs + (knob to next))
    }

    /** Fabric values back to their defaults; material, preset, appearance and stitch stay. */
    fun resetKnobs(): CustomiseState = copy(knobs = FabricKnob.entries.associateWith { it.default })

    val isDefault: Boolean get() = FabricKnob.entries.all { value(it) == it.default }

    fun withMaterial(next: Material): CustomiseState = if (next ==
        material
    ) {
        this
    } else {
        copy(material = next, presetKey = FabricPresets.forMaterial(next).first().key)
    }

    /** Keeps the current preset when [key] is unknown or of the other material. */
    fun withPreset(key: String): CustomiseState =
        if (FabricPresets.byKey(key)?.material == material) copy(presetKey = key) else this

    fun withAppearance(next: String): CustomiseState = if (next in
        APPEARANCES
    ) {
        copy(appearance = next)
    } else {
        this
    }

    fun withStitch(next: StitchStyle): CustomiseState = copy(stitch = next)

    fun toChoice(): FabricChoice = FabricChoice(
        preset = presetKey,
        appearance = appearance,
        shade = value(FabricKnob.SHADE).roundToInt(),
        stitch = stitch.name,
        textureIntensity = value(FabricKnob.TEXTURE),
        weaveScale = value(FabricKnob.WEAVE),
        zoom = value(FabricKnob.ZOOM)
    )

    companion object {
        val APPEARANCES = listOf("LIGHT", "DARK", FabricChoice.SYSTEM)
        private const val HUNDRED = 100f

        /**
         * The state for a stored choice (a saved preset). Unknown values give defaults and numbers
         * are clamped to the knob ranges, like a stored config on read.
         */
        fun from(choice: FabricChoice): CustomiseState {
            val preset = FabricPresets.byKey(choice.preset)
                ?: checkNotNull(FabricPresets.byKey(FabricChoice.DEFAULT_PRESET))
            val raw = mapOf(
                FabricKnob.SHADE to choice.shade.toFloat(),
                FabricKnob.TEXTURE to choice.textureIntensity,
                FabricKnob.WEAVE to choice.weaveScale,
                FabricKnob.ZOOM to choice.zoom
            )
            return CustomiseState(
                material = preset.material,
                presetKey = preset.key,
                appearance = choice.appearance.takeIf { it in APPEARANCES } ?: FabricChoice.SYSTEM,
                knobs = raw.mapValues { (knob, value) -> value.coerceIn(knob.range) },
                stitch = StitchStyle.entries.firstOrNull { it.name == choice.stitch }
                    ?: StitchStyle.RUNNING
            )
        }
    }
}
