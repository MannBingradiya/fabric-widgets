package com.widgets.widgetsapp.widgets.preview

import com.widgets.widgetsapp.core.fabric.color.FabricPreset
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import com.widgets.widgetsapp.core.fabric.color.Material
import com.widgets.widgetsapp.core.fabric.engine.StitchStyle
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import timber.log.Timber

/**
 * What the v0.5 debug screen has picked (PLAN_02 "Minimal UI for the slice"): material, a preset
 * of that material (all presets, Pro ones included; no gating before billing), appearance and
 * stitch. Changing the material picks that material's first preset.
 */
data class SliceSelection(
    val material: Material = Material.LINEN,
    val presetKey: String = FabricChoice.DEFAULT_PRESET,
    val appearance: String = FabricChoice.SYSTEM,
    val stitch: StitchStyle = StitchStyle.RUNNING
) {
    val presets: List<FabricPreset> get() = FabricPresets.forMaterial(material)

    fun withMaterial(next: Material): SliceSelection {
        if (next == material) return this
        val first = FabricPresets.forMaterial(next).first().key
        Timber.d("debug material %s, preset %s", next, first)
        return copy(material = next, presetKey = first)
    }

    /** Keeps the current preset when [key] is unknown or of the other material. */
    fun withPreset(key: String): SliceSelection {
        val found = FabricPresets.byKey(key)
        if (found == null || found.material != material) {
            Timber.w("debug preset %s not in %s: ignored", key, material)
            return this
        }
        return copy(presetKey = key)
    }

    fun withAppearance(next: String): SliceSelection =
        if (next in APPEARANCES) copy(appearance = next) else this

    fun withStitch(next: StitchStyle): SliceSelection = copy(stitch = next)

    fun toChoice(): FabricChoice =
        FabricChoice(preset = presetKey, appearance = appearance, stitch = stitch.name)

    companion object {
        val APPEARANCES = listOf("LIGHT", "DARK", FabricChoice.SYSTEM)
    }
}
