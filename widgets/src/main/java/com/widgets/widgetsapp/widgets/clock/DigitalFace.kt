package com.widgets.widgetsapp.widgets.clock

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.core.fabric.engine.PatchGeometry
import com.widgets.widgetsapp.widgets.R
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import timber.log.Timber

/**
 * The digital clock faces (prototype `R.dg`, layout "L"): a big `h:mm` time over a date line,
 * left-aligned and centred vertically. [layout] is the widget layout with the `TextClock`s in the
 * face's font; [wave] adds the accent wave along the bottom.
 */
enum class DigitalFace(val layout: Int, val wave: Boolean, val serif: Boolean) {
    /** `clock-dg0` Ocean: DM Sans 600 and the accent wave. */
    OCEAN(R.layout.widget_clock_dg0, wave = true, serif = false),

    /** `clock-dg1` Serif: Fraunces 600, no wave. */
    SERIF(R.layout.widget_clock_dg1, wave = false, serif = true);

    fun typeface(context: Context): Typeface =
        if (serif) ClockFonts.serif(context) else ClockFonts.sans(context)

    companion object {
        /** Time when the phone uses the 12-hour clock (no AM/PM, as in the prototype). */
        const val TIME_12 = "h:mm"

        /** Time when the phone uses the 24-hour clock. */
        const val TIME_24 = "HH:mm"

        /** Date line (prototype date format 0). */
        const val DATE = "EEE, d MMM"

        /** Weight of the time, as `fontVariationSettings` (variable fonts). */
        const val WEIGHT = 600

        /** Letter spacing of the time in em. */
        const val TIME_TRACKING = -0.02f

        /** The face for [definitionId]; an unknown id gets Ocean (logged). */
        fun forDefinition(definitionId: String): DigitalFace = when (definitionId) {
            ClockDigital.DEFINITION_ID -> OCEAN
            ClockDigital.SERIF_ID -> SERIF
            else -> OCEAN.also { Timber.w("no digital face for %s: Ocean used", definitionId) }
        }
    }
}

/**
 * Where the digital clock text sits, in pixels: the patch inside the bake, the padding inside the
 * patch, the text sizes and the wave height. Sizes follow the prototype's container units (time
 * min(38% of height, 23% of width), date min(12.5% of height, 7.8% of width), padding 8% of the
 * short side), with the padding at least [ClockGeometry.INSET_DP] so text clears the stitches.
 */
data class DigitalLayout(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
    val paddingPx: Int,
    val timePx: Float,
    val datePx: Float,
    val waveHeightPx: Int,
    val bottomRadiusPx: Float
) {
    companion object {
        private const val TIME_OF_HEIGHT = 0.38f
        private const val TIME_OF_WIDTH = 0.23f
        private const val DATE_OF_HEIGHT = 0.125f
        private const val DATE_OF_WIDTH = 0.078f
        private const val PADDING_OF_SIDE = 0.08f
        private const val WAVE_OF_HEIGHT = 0.3f

        fun of(spec: FabricSpec): DigitalLayout {
            val d = spec.density
            val patch = PatchGeometry.patch(
                spec.shape,
                spec.widthPx / d.toDouble(),
                spec.heightPx / d.toDouble(),
                spec.cornerRadiusDp.toDouble(),
                spec.shadow
            )
            val w = max(1, (patch.width * d).roundToInt())
            val h = max(1, (patch.height * d).roundToInt())
            val pad = max(ClockGeometry.INSET_DP.toFloat() * d, PADDING_OF_SIDE * min(w, h))
            return DigitalLayout(
                left = (patch.left * d).roundToInt(),
                top = (patch.top * d).roundToInt(),
                width = w,
                height = h,
                paddingPx = pad.roundToInt(),
                timePx = min(TIME_OF_HEIGHT * h, TIME_OF_WIDTH * w),
                datePx = min(DATE_OF_HEIGHT * h, DATE_OF_WIDTH * w),
                waveHeightPx = max(1, (WAVE_OF_HEIGHT * h).roundToInt()),
                bottomRadiusPx = (patch.bottomRadius * d).toFloat()
            )
        }
    }
}

/** The accent wave (prototype path in a 100 × 20 box, opacity 0.4) as a bitmap. */
object WaveBaker {
    private const val BOX_W = 100f
    private const val BOX_H = 20f
    private const val WAVE_ALPHA = 102 // 0.4 of 255
    private const val RGB = 0xFFFFFF

    /** [widthPx] × [heightPx], with the bottom corners rounded by [bottomRadiusPx] like the patch. */
    fun bake(widthPx: Int, heightPx: Int, accent: Int, bottomRadiusPx: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(max(1, widthPx), max(1, heightPx), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { density = Bitmap.DENSITY_NONE }
        val r = bottomRadiusPx
        val clip = Path().apply {
            addRoundRect(
                RectF(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat()),
                floatArrayOf(0f, 0f, 0f, 0f, r, r, r, r),
                Path.Direction.CW
            )
        }
        canvas.clipPath(clip)
        canvas.scale(bitmap.width / BOX_W, bitmap.height / BOX_H)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (WAVE_ALPHA shl 24) or (accent and RGB)
            style = Paint.Style.FILL
        }
        canvas.drawPath(wave(), paint)
        Timber.v("wave baked %dx%d", bitmap.width, bitmap.height)
        return bitmap
    }

    /** `M0 10 Q12 0 25 10 T50 10 T75 10 T100 10 V20 H0 Z`, smooth curves expanded. */
    @Suppress("MagicNumber")
    fun wave(): Path = Path().apply {
        moveTo(0f, 10f)
        quadTo(12f, 0f, 25f, 10f)
        quadTo(38f, 20f, 50f, 10f)
        quadTo(62f, 0f, 75f, 10f)
        quadTo(88f, 20f, 100f, 10f)
        lineTo(100f, 20f)
        lineTo(0f, 20f)
        close()
    }
}
