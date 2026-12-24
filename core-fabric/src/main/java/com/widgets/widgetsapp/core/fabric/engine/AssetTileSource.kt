package com.widgets.widgetsapp.core.fabric.engine

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import timber.log.Timber

/**
 * Tiles bundled in `core-fabric/src/main/assets/tiles/` (E3, built by scripts/tiles/build_tiles.py).
 * Decoded lazily, once per file, and kept for the process; a missing or broken file returns null,
 * so the engine skips that layer and the file is not tried again. Thread-safe: callers that ask for
 * a file while it is decoding wait for that decode instead of starting another (#120).
 * [open] reads `tiles/<file>`; the [AssetManager] constructor is the one the app uses.
 */
class AssetTileSource(private val open: (String) -> InputStream) : TileSource {
    constructor(assets: AssetManager) : this({ path -> assets.open(path) })

    private val files = ConcurrentHashMap<String, Lazy<Bitmap?>>()

    override fun tile(name: String): Bitmap? {
        val file = fileFor(name)
        if (file == null) {
            Timber.w("no tile file for %s", name)
            return null
        }
        return files.computeIfAbsent(file) { f -> lazy { load(f) } }.value
    }

    private fun load(file: String): Bitmap? {
        val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val bitmap = try {
            open("$DIR/$file").use { BitmapFactory.decodeStream(it, null, options) }
        } catch (e: IOException) {
            Timber.w(e, "tile %s missing: layer skipped", file)
            null
        }
        if (bitmap == null) return null
        Timber.d("tile %s: %dx%d", file, bitmap.width, bitmap.height)
        return bitmap
    }

    companion object {
        const val DIR = "tiles"

        /** Ivory and Pearl use the 0.17 amplitude tile (02 §7); other Linen presets share 0.15. */
        private val BRIGHT_LINEN = setOf("linen-ivory", "linen-pearl")

        /** Engine tile name (see [TileNames]) to the bundled file, or null if none exists. */
        fun fileFor(name: String): String? = when {
            name == TileNames.FOLD -> "fold.webp"
            name == TileNames.WARP -> "warp.webp"
            name in BRIGHT_LINEN -> "linen-bright.webp"
            name.startsWith("linen-") -> "linen.webp"
            name == "denim-raw" -> "denim-raw.webp"
            name == "denim-wash" -> "denim-wash.webp"
            else -> null
        }
    }
}
