package com.widgets.widgetsapp.widgets.clock

import android.content.Context
import android.content.res.Resources
import android.graphics.Typeface
import com.widgets.widgetsapp.core.design.R
import timber.log.Timber

/** The bundled serif (Fraunces, D11) for baked dial numerals, loaded once per process. */
object ClockFonts {
    @Volatile
    private var serif: Typeface? = null

    /** Falls back to the system serif if the font cannot be read (logged). */
    fun serif(context: Context): Typeface = serif ?: load(context).also { serif = it }

    private fun load(context: Context): Typeface = try {
        context.resources.getFont(R.font.fraunces).also { Timber.d("clock serif loaded") }
    } catch (e: Resources.NotFoundException) {
        Timber.w(e, "clock serif missing: system serif used")
        Typeface.SERIF
    }
}
