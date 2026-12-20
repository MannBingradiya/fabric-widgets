package com.widgets.widgetsapp.core.fabric.color

import kotlin.math.abs
import timber.log.Timber

/** User colour choices; null means "use the default". All `0xRRGGBB`. */
data class ColorOverrides(
    val ink: Int? = null,
    val secondaryInk: Int? = null,
    val accent: Int? = null,
    val thread: Int? = null
)

data class ColorRequest(
    val preset: FabricPreset,
    val appearance: Appearance,
    /** -30..30: percent toward black (negative) or white (positive), clamped. */
    val shade: Int = 0,
    val overrides: ColorOverrides = ColorOverrides(),
    /** Category default accent (03 §5); Linen only, like the prototype. */
    val categoryAccent: Int? = null
)

/**
 * Final colours, plus the roles where a user colour misses the minimum (shown as a hint).
 * [shade] is the shade applied after the per-preset clamp.
 */
data class ResolvedColors(
    val base: Int,
    val shade: Int,
    val ink: Int,
    val secondaryInk: Int,
    val accent: Int,
    val thread: Int,
    val hints: Set<ContrastRole>
)

/**
 * Colour resolution (01 §6, 02 §6): preset colours for the appearance, then shade, then user
 * overrides, then secondary text (ink blended 30% toward base), then the contrast guard against
 * the base colour. After a bake, [forBackground] runs the guard again against the average baked
 * colour behind the text (02 §6 step 1).
 */
object ColorResolver {
    const val MAX_SHADE = 30
    private const val SECONDARY_BLEND = 0.3
    private const val LINEN_THREAD_BLEND = 0.3
    private const val DARK_CATEGORY_LIFT = 0.25
    private const val PERCENT = 100.0
    private const val WHITE = 0xFFFFFF
    private const val BLACK = 0x000000

    fun resolve(request: ColorRequest): ResolvedColors {
        val preset = request.preset
        val colors = preset.colors(request.appearance)
        val linen = preset.material == Material.LINEN
        val dark = request.appearance == Appearance.DARK

        val categoryAccent = request.categoryAccent?.takeIf { linen }
            ?.let { if (dark) ColorMath.mix(it, WHITE, DARK_CATEGORY_LIFT) else it }
        val defaultAccent = categoryAccent ?: colors.accent
        val shade = safeShade(preset.key, colors, defaultAccent, request.shade)
        val base = shaded(colors.base, shade)

        val o = request.overrides
        val hints = mutableSetOf<ContrastRole>()
        val ink = guard(o.ink ?: colors.ink, o.ink != null, base, ContrastRole.PRIMARY_TEXT, hints)
        val secondary = guard(
            o.secondaryInk ?: ColorMath.mix(ink, base, SECONDARY_BLEND),
            o.secondaryInk != null,
            base,
            ContrastRole.SECONDARY_TEXT,
            hints
        )
        val accent =
            guard(
                o.accent ?: defaultAccent,
                o.accent != null,
                base,
                ContrastRole.ACCENT_GRAPHIC,
                hints
            )
        val thread =
            o.thread ?: if (linen) ColorMath.mix(accent, ink, LINEN_THREAD_BLEND) else accent

        Timber.d(
            "resolve %s %s shade=%d overrides=%s hints=%s",
            preset.key,
            request.appearance,
            shade,
            o != ColorOverrides(),
            hints
        )
        return ResolvedColors(base, shade, ink, secondary, accent, thread, hints)
    }

    /**
     * Runs the guard for ink, secondary text and accent again against [background], the average
     * baked colour behind the text (02 §6 step 1). Defaults move; user colours from [request] stay
     * and are flagged. Base and thread are kept: the bake already used them.
     */
    fun forBackground(
        request: ColorRequest,
        resolved: ResolvedColors,
        background: Int
    ): ResolvedColors {
        val o = request.overrides
        val hints = resolved.hints.toMutableSet()
        val ink = guard(resolved.ink, o.ink != null, background, ContrastRole.PRIMARY_TEXT, hints)
        val secondary = guard(
            resolved.secondaryInk,
            o.secondaryInk != null,
            background,
            ContrastRole.SECONDARY_TEXT,
            hints
        )
        val accent = guard(
            resolved.accent,
            o.accent != null,
            background,
            ContrastRole.ACCENT_GRAPHIC,
            hints
        )
        val result = resolved.copy(
            ink = ink,
            secondaryInk = secondary,
            accent = accent,
            hints = hints
        )
        if (result != resolved) {
            Timber.d(
                "text colours moved for baked background of %s %s",
                request.preset.key,
                request.appearance
            )
        }
        return result
    }

    private fun shaded(base: Int, shade: Int): Int = if (shade == 0) {
        base
    } else {
        ColorMath.mix(base, if (shade > 0) WHITE else BLACK, abs(shade) / PERCENT)
    }

    /**
     * Clamps [requested] to +/-[MAX_SHADE], then steps it back toward 0 until the guard can reach
     * every minimum for the preset's default colours (decision: clamp shade per preset). Most
     * presets keep the full range; a few stop at 24 to 27.
     */
    private fun safeShade(key: String, colors: PresetColors, accent: Int, requested: Int): Int {
        val limit = requested.coerceIn(-MAX_SHADE, MAX_SHADE)
        val step = if (limit > 0) -1 else 1
        var shade = limit
        while (shade != 0 && !reachable(colors, accent, shaded(colors.base, shade))) shade += step
        if (shade != limit) Timber.w("shade %d clamped to %d for %s", requested, shade, key)
        return shade
    }

    private fun reachable(colors: PresetColors, accent: Int, base: Int): Boolean =
        ContrastGuard.canReach(colors.ink, base, ContrastRole.PRIMARY_TEXT) &&
            ContrastGuard.canReach(
                ColorMath.mix(colors.ink, base, SECONDARY_BLEND),
                base,
                ContrastRole.SECONDARY_TEXT
            ) &&
            ContrastGuard.canReach(accent, base, ContrastRole.ACCENT_GRAPHIC)

    /** Defaults are moved by the guard; user colours are kept and flagged (02 §6 step 4). */
    private fun guard(
        color: Int,
        userChosen: Boolean,
        base: Int,
        role: ContrastRole,
        hints: MutableSet<ContrastRole>
    ): Int {
        if (!userChosen) return ContrastGuard.ensure(color, base, role).color
        if (ColorMath.contrast(color, base) < role.minimum) {
            Timber.w(
                IllegalArgumentException("user colour under $role"),
                "user colour kept, hint shown"
            )
            hints += role
        }
        return color
    }
}
