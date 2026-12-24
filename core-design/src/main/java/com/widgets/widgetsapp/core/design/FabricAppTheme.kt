package com.widgets.widgetsapp.core.design

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

/** Tokens of the current theme, for colours Material 3 has no slot for (muted text, lines). */
val LocalAppTokens = staticCompositionLocalOf { AppTokenSets.LINEN_LIGHT }

/** Material 3 colour scheme built from [tokens]; dynamic colour is never used (STYLE_GUIDE §3). */
fun colorSchemeOf(tokens: AppTokens, dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = tokens.accent,
        onPrimary = tokens.onAccent,
        secondary = tokens.accent,
        onSecondary = tokens.onAccent,
        background = tokens.background,
        onBackground = tokens.ink,
        surface = tokens.surface,
        onSurface = tokens.ink,
        surfaceVariant = tokens.background,
        onSurfaceVariant = tokens.muted,
        surfaceContainer = tokens.surface,
        surfaceContainerLow = tokens.surface,
        surfaceContainerHigh = tokens.surface,
        outline = tokens.muted,
        outlineVariant = tokens.line,
        secondaryContainer = tokens.line,
        onSecondaryContainer = tokens.ink
    )
}

/** App theme for the chosen material ([denim]) and appearance ([dark]). */
@Composable
fun FabricAppTheme(denim: Boolean, dark: Boolean, content: @Composable () -> Unit) {
    val tokens = AppTokenSets.of(denim, dark)
    CompositionLocalProvider(LocalAppTokens provides tokens) {
        MaterialTheme(colorScheme = colorSchemeOf(tokens, dark), content = content)
    }
}
