package com.widgets.widgetsapp.widgets.clock

import android.content.Context
import android.content.res.Resources
import android.graphics.Typeface
import com.widgets.widgetsapp.core.design.R
import timber.log.Timber

/**
 * The bundled fonts (D11) for baked clock text, each loaded once per process: Fraunces (serif) and
 * DM Sans (sans).
 */
object ClockFonts {
    @Volatile
    private var serif: Typeface? = null

    @Volatile
    private var sans: Typeface? = null

    /** Falls back to the system serif if the font cannot be read (logged). */
    fun serif(context: Context): Typeface =
        serif ?: load(context, R.font.fraunces, "serif", Typeface.SERIF).also { serif = it }

    /** Falls back to the system sans serif if the font cannot be read (logged). */
    fun sans(context: Context): Typeface =
        sans ?: load(context, R.font.dm_sans, "sans", Typeface.SANS_SERIF).also { sans = it }

    private fun load(context: Context, font: Int, name: String, fallback: Typeface): Typeface =
        try {
            context.resources.getFont(font).also { Timber.d("clock %s loaded", name) }
        } catch (e: Resources.NotFoundException) {
            Timber.w(e, "clock %s missing: system font used", name)
            fallback
        }
}
