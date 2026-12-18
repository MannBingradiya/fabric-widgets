package com.widgets.widgetsapp.spike.bake

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.IOException
import timber.log.Timber

/**
 * Loads the prototype texture tiles. They are extracted from the prototype HTML at build time
 * into generated assets (`spike_tiles/<name>.jpg`, task `extractPrototypeTiles`); none is committed.
 */
class TileStore(private val assets: AssetManager) {
    private val cache = HashMap<String, Bitmap>()

    @Synchronized
    fun tile(name: String): Bitmap? {
        cache[name]?.let { return it }
        Timber.v("tile %s: loading", name)
        return try {
            assets.open("spike_tiles/$name.jpg").use { BitmapFactory.decodeStream(it) }
                ?.also {
                    cache[name] = it
                    Timber.d("tile %s: %dx%d", name, it.width, it.height)
                }
        } catch (e: IOException) {
            Timber.w(e, "tile %s missing: layer skipped", name)
            null
        }
    }
}
