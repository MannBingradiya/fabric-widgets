package com.widgets.widgetsapp.core.fabric.color

/** Fabric material (02 §3). */
enum class Material { LINEN, DENIM }

/** Widget appearance after `SYSTEM` is resolved against the device setting. */
enum class Appearance { LIGHT, DARK }

/** Base, ink and accent of one preset in one appearance, as `0xRRGGBB`. */
data class PresetColors(val base: Int, val ink: Int, val accent: Int)

data class FabricPreset(
    val key: String,
    val name: String,
    val material: Material,
    val light: PresetColors,
    val dark: PresetColors,
    val free: Boolean
) {
    fun colors(appearance: Appearance): PresetColors =
        if (appearance == Appearance.DARK) dark else light
}

/**
 * The 15 presets (02 §3: 10 Linen, 5 Denim; free tier from 03 §6). Values are the prototype's
 * `LP`/`DP` tables (`docs/knowledge/Prototype/`), which fill 02 §3's [Source needed]: this
 * palette reproduces the 01 D8 / 02 §6 audit exactly (18 of 30 secondary-text cases under 4.5
 * without the guard), checked by `ContrastGateTest`. One change from the prototype (user
 * decision): Slate Light base #61758b -> #5d7085 (4% toward black), because no text colour
 * reaches 5.0 on the original (white 4.75, black 4.43); at 3% the cream ink still gives 4.99.
 */
object FabricPresets {
    /** Parses "base ink accent" (three `#rrggbb` separated by spaces). */
    private fun colors(triple: String): PresetColors {
        val (base, ink, accent) = triple.split(' ').map(ColorMath::parse)
        return PresetColors(base, ink, accent)
    }

    private fun preset(
        key: String,
        name: String,
        material: Material,
        light: String,
        dark: String,
        free: Boolean
    ) = FabricPreset(key, name, material, colors(light), colors(dark), free)

    val ALL: List<FabricPreset> = listOf(
        preset(
            key = "ivory",
            name = "Ivory",
            material = Material.LINEN,
            light = "#f1e9d8 #2e2b27 #c8a96a",
            dark = "#4d4a43 #efe8d8 #d2b57a",
            free = true
        ),
        preset(
            key = "oat",
            name = "Oatmeal",
            material = Material.LINEN,
            light = "#d9cbb0 #3a2a1d #8c6a3a",
            dark = "#5b5141 #f0e6d2 #c9a063",
            free = true
        ),
        preset(
            key = "sand",
            name = "Sand",
            material = Material.LINEN,
            light = "#cdb893 #46301f #8a5a3a",
            dark = "#66543b #f2e4cb #c79468",
            free = false
        ),
        preset(
            key = "pearl",
            name = "Pearl",
            material = Material.LINEN,
            light = "#e6e7e3 #33363a #7f93a5",
            dark = "#4b4f52 #eceae4 #9db0c2",
            free = false
        ),
        preset(
            key = "sage",
            name = "Sage",
            material = Material.LINEN,
            light = "#a9b895 #1f3a2a #3f6b4a",
            dark = "#3f4b3c #e4efd9 #9cc08c",
            free = false
        ),
        preset(
            key = "rose",
            name = "Rose",
            material = Material.LINEN,
            light = "#dcbdb8 #4a2038 #b87b84",
            dark = "#5b4046 #f3dfe0 #d9a0aa",
            free = false
        ),
        preset(
            key = "mist",
            name = "Mist",
            material = Material.LINEN,
            light = "#b9c8d1 #27394a #4f6d8a",
            dark = "#3d4a55 #e3edf3 #8fb0cc",
            free = false
        ),
        preset(
            key = "cocoa",
            name = "Cocoa",
            material = Material.LINEN,
            light = "#7e6553 #f4eadb #e0cba8",
            dark = "#44372e #f4eadb #d9c3a0",
            free = false
        ),
        preset(
            key = "terra",
            name = "Terracotta",
            material = Material.LINEN,
            light = "#c4896a #3b2316 #f3dec2",
            dark = "#6c402d #f6e4d0 #f1c9a0",
            free = false
        ),
        preset(
            key = "char",
            name = "Charcoal",
            material = Material.LINEN,
            light = "#4b4b4a #f1ede4 #bdb7aa",
            dark = "#2d2d2d #ece8df #a9a399",
            free = true
        ),
        preset(
            key = "indigo",
            name = "Indigo",
            material = Material.DENIM,
            light = "#2d4c78 #f1e8d0 #d6b36a",
            dark = "#1b2f4f #eadfc4 #d6b36a",
            free = true
        ),
        preset(
            key = "washed",
            name = "Washed",
            material = Material.DENIM,
            light = "#8ba6c1 #1d3350 #f3e9cf",
            dark = "#4b627d #e6edf5 #e2d2a4",
            free = false
        ),
        preset(
            key = "slate",
            name = "Slate",
            material = Material.DENIM,
            light = "#5d7085 #f0ede4 #e1cf9f",
            dark = "#38434f #e6e9ee #d9c58f",
            free = false
        ),
        preset(
            key = "midnight",
            name = "Midnight",
            material = Material.DENIM,
            light = "#1d2d49 #e9e2cd #b8cbe3",
            dark = "#101a2b #dbe3ee #9fb6d6",
            free = true
        ),
        preset(
            key = "ecru",
            name = "Ecru",
            material = Material.DENIM,
            light = "#e8e0cd #1e3350 #2d4c78",
            dark = "#3a3a38 #e7e1d0 #8fb0dc",
            free = false
        )
    )

    fun byKey(key: String): FabricPreset? = ALL.firstOrNull { it.key == key }

    fun forMaterial(material: Material): List<FabricPreset> = ALL.filter { it.material == material }
}
