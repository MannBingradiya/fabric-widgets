@file:Suppress("MagicNumber") // prototype SVG coordinates in a 24-unit viewBox, named in the KDoc

package com.widgets.widgetsapp.widgets.weather

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * The prototype's weather icons (`WXI`, a 24-unit SVG viewBox) drawn on a canvas. SVG arcs
 * (`a r r 0 0 1 x y`: small arc, clockwise) become [Path.arcTo] through [arcCentre].
 */
object WeatherIcons {
    private const val SUN = 0xFFE8B84A.toInt()
    private const val CLOUD_FILL = 0xFFFBF7EE.toInt()
    private const val CLOUD_LINE = 0x38000000 // rgba(0,0,0,.22)
    private const val RAIN = 0xFF5F86B0.toInt()
    private const val SHADOW = 0x2E000000 // drop-shadow rgba(0,0,0,.18)
    private const val VIEW = 24f
    private const val FULL_TURN = 360f

    /** Draws [icon] in the [size]-pixel square at ([left], [top]). [px] is one CSS pixel. */
    fun draw(canvas: Canvas, icon: WeatherIcon, left: Float, top: Float, size: Float, px: Float) {
        val s = size / VIEW
        canvas.save()
        canvas.translate(left, top)
        canvas.scale(s, s)
        val shadow = { p: Paint -> p.setShadowLayer(2f * px / s, 0f, px / s, SHADOW) }
        when (icon) {
            WeatherIcon.SUN -> sun(canvas, 12f, 12f, 5f, rays = true, shadow)
            WeatherIcon.PARTLY -> {
                sun(canvas, 9f, 9f, 4f, rays = false, shadow)
                cloud(canvas, Cloud.PARTLY, shadow)
            }
            WeatherIcon.CLOUD -> cloud(canvas, Cloud.FULL, shadow)
            WeatherIcon.RAIN -> {
                cloud(canvas, Cloud.RAIN, shadow)
                val drops = stroke(RAIN, 1.6f)
                listOf(8f, 12f, 16f).forEach { x -> canvas.drawLine(x, 18f, x - 1f, 21f, drops) }
            }
        }
        canvas.restore()
    }

    /** `sun`: a circle r 5 and 8 rays (stroke 1.8); `pc` uses a circle r 4 alone. */
    private fun sun(
        c: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        rays: Boolean,
        shadow: (Paint) -> Unit
    ) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SUN }.also(shadow)
        c.drawCircle(cx, cy, r, fill)
        if (!rays) return
        val ray = stroke(SUN, 1.8f)
        RAYS.forEach { (x0, y0, x1, y1) -> c.drawLine(x0, y0, x1, y1, ray) }
    }

    /** One cloud outline: left arc, top arc, right arc, then the flat base. */
    private enum class Cloud(
        val start: PointF,
        val leftR: Float,
        val leftTop: PointF,
        val topR: Float,
        val topEnd: PointF,
        val rightR: Float,
        val end: PointF
    ) {
        /** `pc`: M8 20 a4 4 0 0 1 0-8 a5.5 5.5 0 0 1 10.5 1.5 A3.3 3.3 0 0 1 18 20z */
        PARTLY(
            PointF(8f, 20f),
            4f,
            PointF(8f, 12f),
            5.5f,
            PointF(18.5f, 13.5f),
            3.3f,
            PointF(18f, 20f)
        ),

        /** `cloud`: M7 19 a4.5 4.5 0 0 1 0-9 a6 6 0 0 1 11.5 1.5 A3.8 3.8 0 0 1 18 19z */
        FULL(
            PointF(7f, 19f),
            4.5f,
            PointF(7f, 10f),
            6f,
            PointF(18.5f, 11.5f),
            3.8f,
            PointF(18f, 19f)
        ),

        /** `rain`: the same cloud 4 units higher (M7 15 ... 18 15z). */
        RAIN(PointF(7f, 15f), 4.5f, PointF(7f, 6f), 6f, PointF(18.5f, 7.5f), 3.8f, PointF(18f, 15f))
    }

    private fun cloud(c: Canvas, cloud: Cloud, shadow: (Paint) -> Unit) {
        val path = Path().apply {
            moveTo(cloud.start.x, cloud.start.y)
            arc(this, cloud.start, cloud.leftTop, cloud.leftR)
            arc(this, cloud.leftTop, cloud.topEnd, cloud.topR)
            arc(this, cloud.topEnd, cloud.end, cloud.rightR)
            close()
        }
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CLOUD_FILL }.also(shadow))
        c.drawPath(path, stroke(CLOUD_LINE, 1f).apply { strokeCap = Paint.Cap.BUTT })
    }

    /** Adds the small clockwise arc of radius [r] from [from] to [to]. */
    private fun arc(path: Path, from: PointF, to: PointF, r: Float) {
        val centre = arcCentre(from, to, r)
        val start = angle(centre, from)
        var sweep = angle(centre, to) - start
        if (sweep < 0) sweep += FULL_TURN
        path.arcTo(RectF(centre.x - r, centre.y - r, centre.x + r, centre.y + r), start, sweep)
    }

    /**
     * Centre of the circle of radius [r] through [p1] and [p2] for an SVG arc with large-arc 0 and
     * sweep 1 (SVG 1.1 F.6.5, no rotation). A radius too small for the chord is scaled up, as SVG
     * does.
     */
    fun arcCentre(p1: PointF, p2: PointF, r: Float): PointF {
        val hx = (p1.x - p2.x) / 2f
        val hy = (p1.y - p2.y) / 2f
        val d2 = hx * hx + hy * hy
        val coef = sqrt(((r * r - d2) / d2).coerceAtLeast(0f))
        return PointF(coef * hy + (p1.x + p2.x) / 2f, -coef * hx + (p1.y + p2.y) / 2f)
    }

    private fun angle(c: PointF, p: PointF): Float =
        Math.toDegrees(atan2((p.y - c.y).toDouble(), (p.x - c.x).toDouble())).toFloat()

    private fun stroke(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
    }

    /** `M12 2v3M12 19v3M2 12h3M19 12h3M5 5l2 2M17 17l2 2M19 5l-2 2M7 17l-2 2` */
    private val RAYS = listOf(
        listOf(12f, 2f, 12f, 5f),
        listOf(12f, 19f, 12f, 22f),
        listOf(2f, 12f, 5f, 12f),
        listOf(19f, 12f, 22f, 12f),
        listOf(5f, 5f, 7f, 7f),
        listOf(17f, 17f, 19f, 19f),
        listOf(19f, 5f, 17f, 7f),
        listOf(7f, 17f, 5f, 19f)
    )
}
