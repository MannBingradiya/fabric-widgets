package com.widgets.widgetsapp.core.fabric.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import java.io.File
import kotlin.math.abs
import kotlin.math.max

/**
 * Pixel comparison for the E4 golden tests. Bakes may differ slightly between the Windows and
 * Linux builds of Robolectric's native graphics (anti-aliasing, blur), so a match is judged by
 * tolerance, not by equal bytes.
 */
object GoldenImage {
    /** Largest allowed mean absolute difference per channel, in 0..255 steps. */
    const val MAX_MEAN_DIFF = 1.0

    /** A pixel counts as changed when one channel differs by more than this. */
    const val PIXEL_THRESHOLD = 16

    /** Largest allowed share of changed pixels. */
    const val MAX_CHANGED_SHARE = 0.005

    private const val DIFF_GAIN = 4

    data class Result(val meanDiff: Double, val changedShare: Double, val sizeMatches: Boolean) {
        val passes: Boolean
            get() = sizeMatches && meanDiff <= MAX_MEAN_DIFF && changedShare <= MAX_CHANGED_SHARE

        override fun toString(): String = if (sizeMatches) {
            "mean diff %.3f (max %.1f), changed %.3f%% (max %.1f%%)".format(
                meanDiff,
                MAX_MEAN_DIFF,
                changedShare * 100,
                MAX_CHANGED_SHARE * 100
            )
        } else {
            "size differs"
        }
    }

    fun compare(expected: Bitmap, actual: Bitmap): Result {
        if (expected.width != actual.width || expected.height != actual.height) {
            return Result(Double.MAX_VALUE, 1.0, sizeMatches = false)
        }
        val a = pixels(expected)
        val b = pixels(actual)
        var sum = 0L
        var changed = 0
        for (i in a.indices) {
            val d = channelDiffs(a[i], b[i])
            sum += d.sum()
            if (d.max() > PIXEL_THRESHOLD) changed++
        }
        return Result(sum / (a.size * CHANNELS.toDouble()), changed / a.size.toDouble(), true)
    }

    /** Absolute difference per pixel (largest channel), amplified so small drifts show. */
    fun diffImage(expected: Bitmap, actual: Bitmap): Bitmap {
        val w = max(expected.width, actual.width)
        val h = max(expected.height, actual.height)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val inside = x < expected.width &&
                    y < expected.height &&
                    x < actual.width &&
                    y < actual.height
                val v = if (inside) {
                    channelDiffs(expected.getPixel(x, y), actual.getPixel(x, y)).max()
                } else {
                    MAX_CHANNEL
                }
                val g = (v * DIFF_GAIN).coerceAtMost(MAX_CHANNEL)
                out.setPixel(x, y, Color.argb(MAX_CHANNEL, g, g, g))
            }
        }
        return out
    }

    fun read(file: File): Bitmap? = file.takeIf(File::isFile)?.let {
        val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        BitmapFactory.decodeFile(it.path, options)
    }

    fun write(bitmap: Bitmap, file: File) {
        file.parentFile?.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private const val CHANNELS = 4
    private const val MAX_CHANNEL = 255

    private fun pixels(b: Bitmap): IntArray =
        IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }

    private fun channelDiffs(p: Int, q: Int): IntArray = intArrayOf(
        abs(Color.alpha(p) - Color.alpha(q)),
        abs(Color.red(p) - Color.red(q)),
        abs(Color.green(p) - Color.green(q)),
        abs(Color.blue(p) - Color.blue(q))
    )
}
