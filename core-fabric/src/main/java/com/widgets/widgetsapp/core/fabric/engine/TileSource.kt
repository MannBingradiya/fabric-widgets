package com.widgets.widgetsapp.core.fabric.engine

import android.graphics.Bitmap
import com.widgets.widgetsapp.core.fabric.color.FabricPreset
import com.widgets.widgetsapp.core.fabric.color.Material

/**
 * Grayscale texture tiles for layers 4 to 7 (02 §7). Returns null when a tile is not available:
 * the engine then skips that layer. Releasable tiles arrive with E3; until then the app has none.
 */
fun interface TileSource {
    fun tile(name: String): Bitmap?

    companion object {
        /** No tiles: base, light, shade, edges and stitches only. */
        val NONE = TileSource { null }
    }
}

/** Tile names the engine asks for. */
object TileNames {
    /** Fold lighting map (layer 4). */
    const val FOLD = "fold"

    /** Warp streaks, 256 x 128 (layer 5). */
    const val WARP = "warp"

    /** Weave tile (layers 6 and 7): per preset for Linen; raw or washed for Denim (prototype). */
    fun weave(preset: FabricPreset): String = when {
        preset.material == Material.LINEN -> "linen-${preset.key}"
        preset.key in WASHED_DENIM -> "denim-wash"
        else -> "denim-raw"
    }

    private val WASHED_DENIM = setOf("washed", "ecru")
}
