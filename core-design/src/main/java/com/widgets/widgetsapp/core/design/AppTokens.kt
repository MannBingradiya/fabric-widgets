package com.widgets.widgetsapp.core.design

import androidx.compose.ui.graphics.Color

/**
 * App colour tokens (STYLE_GUIDE §3: four sets, Linen/Denim x Light/Dark; dynamic colour off).
 * Values are the prototype's CSS variables (`--bg`, `--sf`, `--ink`, `--mut`, `--ln`, `--ac`,
 * `--onac`, `--nav`), kept as written there. They colour the app, not the widgets: widget colours
 * come from the fabric presets and the contrast guard in `:core-fabric`.
 */
data class AppTokens(
    val background: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    val onAccent: Color,
    val navigation: Color
)

/** The four token sets. */
object AppTokenSets {
    val LINEN_LIGHT = AppTokens(
        background = Color(0xFFE8E1D2),
        surface = Color(0xFFF5F0E5),
        ink = Color(0xFF2C2824),
        muted = Color(0xFF766B5C),
        line = Color(0x263C2D19),
        accent = Color(0xFF8A6A3C),
        onAccent = Color(0xFFFFFFFF),
        navigation = Color(0xDBF5F0E5)
    )

    val LINEN_DARK = AppTokens(
        background = Color(0xFF1B1B18),
        surface = Color(0xFF262622),
        ink = Color(0xFFEEE7D8),
        muted = Color(0xFFA79D8B),
        line = Color(0x21FFF5E1),
        accent = Color(0xFFCDB47F),
        onAccent = Color(0xFF1B1B18),
        navigation = Color(0xDB22221E)
    )

    val DENIM_LIGHT = AppTokens(
        background = Color(0xFFE2E8F0),
        surface = Color(0xFFF1F4F9),
        ink = Color(0xFF1D2A3D),
        muted = Color(0xFF5D6F87),
        line = Color(0x261E325A),
        accent = Color(0xFF2D4C78),
        onAccent = Color(0xFFFFFFFF),
        navigation = Color(0xDBF1F4F9)
    )

    val DENIM_DARK = AppTokens(
        background = Color(0xFF0D1422),
        surface = Color(0xFF161F30),
        ink = Color(0xFFE6EDF7),
        muted = Color(0xFF8FA0B8),
        line = Color(0x21C8DCFF),
        accent = Color(0xFF8FB0DC),
        onAccent = Color(0xFF0D1422),
        navigation = Color(0xDB141D2E)
    )

    /** Token set for the chosen material and appearance. */
    fun of(denim: Boolean, dark: Boolean): AppTokens = when {
        denim && dark -> DENIM_DARK
        denim -> DENIM_LIGHT
        dark -> LINEN_DARK
        else -> LINEN_LIGHT
    }
}
