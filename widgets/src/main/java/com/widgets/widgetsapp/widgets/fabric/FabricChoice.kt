package com.widgets.widgetsapp.widgets.fabric

import com.widgets.widgetsapp.core.data.config.ConfigJson
import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.ColorRequest
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import com.widgets.widgetsapp.core.fabric.engine.FabricParams
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.core.fabric.engine.PatchShape
import com.widgets.widgetsapp.core.fabric.engine.StitchStyle
import kotlinx.serialization.Serializable
import timber.log.Timber

/**
 * The fabric part of a widget's stored config (`widget_config.fabricJson`, DATABASE_DESIGN §3.4).
 * Key names match `FabricRanges` in core-data, which clamps the numbers on read. Unknown values
 * fall back to defaults, so a bad row still renders.
 */
@Serializable
data class FabricChoice(
    val preset: String = DEFAULT_PRESET,
    /** LIGHT, DARK or SYSTEM (follows the phone's dark theme). */
    val appearance: String = SYSTEM,
    val shade: Int = 0,
    val stitch: String = StitchStyle.RUNNING.name,
    val textureIntensity: Float = FabricParams.TEXTURE_DEFAULT,
    val weaveScale: Float = FabricParams.WEAVE_DEFAULT,
    val zoom: Float = FabricParams.ZOOM_DEFAULT,
    val backgroundOpacity: Float = 1f
) {
    /**
     * The bake spec at the widget's real size; [night] is the phone's dark theme, [shape] the
     * provider's patch shape.
     */
    fun toSpec(
        widthPx: Int,
        heightPx: Int,
        density: Float,
        instanceId: String,
        night: Boolean,
        shape: PatchShape = PatchShape.ROUNDED_RECT
    ): FabricSpec {
        val presetFound = FabricPresets.byKey(preset)
        if (presetFound == null) Timber.w("unknown preset %s: %s used", preset, DEFAULT_PRESET)
        val look = when (appearance) {
            Appearance.LIGHT.name -> Appearance.LIGHT
            Appearance.DARK.name -> Appearance.DARK
            else -> if (night) Appearance.DARK else Appearance.LIGHT
        }
        return FabricSpec(
            colors = ColorRequest(presetFound ?: defaultPreset(), look, shade),
            widthPx = widthPx,
            heightPx = heightPx,
            density = density,
            instanceId = instanceId,
            stitch = StitchStyle.entries.firstOrNull { it.name == stitch } ?: StitchStyle.RUNNING,
            textureIntensity = textureIntensity,
            weaveScale = weaveScale,
            zoom = zoom,
            backgroundOpacity = backgroundOpacity,
            shape = shape
        )
    }

    fun encode(): String = ConfigJson.default.encodeToString(serializer(), this)

    companion object {
        const val DEFAULT_PRESET = "ivory"
        const val SYSTEM = "SYSTEM"

        private fun defaultPreset() = checkNotNull(FabricPresets.byKey(DEFAULT_PRESET))

        /** Reads stored JSON; anything unreadable gives the default choice (never throws). */
        fun decode(json: String?): FabricChoice {
            if (json.isNullOrBlank()) return FabricChoice()
            return try {
                ConfigJson.default.decodeFromString(serializer(), json)
            } catch (e: IllegalArgumentException) {
                // SerializationException is an IllegalArgumentException.
                Timber.w(e, "fabric json unreadable: default used")
                FabricChoice()
            }
        }
    }
}
