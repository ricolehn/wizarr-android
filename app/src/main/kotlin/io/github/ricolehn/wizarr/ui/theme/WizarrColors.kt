package io.github.ricolehn.wizarr.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

@Immutable
data class WizarrColors(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surface2: Color,
    val surface3: Color,
    val surface4: Color,
    val field: Color,
    val fieldLine: Color,
    val line: Color,
    val fg: Color,
    val fgMuted: Color,
    val fgSubtle: Color,

    val accent: Color,
    val accentFill: Color,
    val onAccentFill: Color,
    val accentText: Color,
    val accentSoft: Color,
    val success: Color,
    val successDot: Color,
    val successSoft: Color,
    val warning: Color,
    val warningDot: Color,
    val warningSoft: Color,
    val danger: Color,
    val dangerFill: Color,
    val dangerSoft: Color,
)

val CinemaDark =
    WizarrColors(
        isDark = true,
        canvas = Color(0xFF0A0C10),
        surface = Color(0xFF12151B),
        surface2 = Color(0xFF1A1E26),
        surface3 = Color(0xFF232833),
        surface4 = Color(0xFF2C3240),
        field = Color(0xFF0D1015),
        fieldLine = Color(0xFF6A7386),
        line = Color(0x12FFFFFF),
        fg = Color(0xFFEEF0F4),
        fgMuted = Color(0xFFA7AFBE),
        fgSubtle = Color(0xFF8D96A7),
        accent = Color(0xFFFE4155),
        accentFill = Color(0xFFD92B42),
        onAccentFill = Color.White,
        accentText = Color(0xFFFF7A88),
        accentSoft = Color(0x24FE4155),
        success = Color(0xFF4ADE80),
        successDot = Color(0xFF22C55E),
        successSoft = Color(0x2422C55E),
        warning = Color(0xFFFBBF24),
        warningDot = Color(0xFFF59E0B),
        warningSoft = Color(0x24F59E0B),
        danger = Color(0xFFFF8A80),
        dangerFill = Color(0xFFB42318),
        dangerSoft = Color(0x24F87171),
    )

val CinemaLight =
    WizarrColors(
        isDark = false,
        canvas = Color(0xFFF1F3F6),
        surface = Color(0xFFFFFFFF),
        surface2 = Color(0xFFF6F7F9),
        surface3 = Color(0xFFECEEF3),
        surface4 = Color(0xFFE1E4EB),
        field = Color(0xFFFFFFFF),
        fieldLine = Color(0xFF858EA0),
        line = Color(0x1410131A),
        fg = Color(0xFF10131A),
        fgMuted = Color(0xFF4F586A),
        fgSubtle = Color(0xFF5D6678),
        accent = Color(0xFFFE4155),
        accentFill = Color(0xFFD92B42),
        onAccentFill = Color.White,
        accentText = Color(0xFFC41F37),
        accentSoft = Color(0xFFFDE8EB),
        success = Color(0xFF13733A),
        successDot = Color(0xFF16A34A),
        successSoft = Color(0xFFE8F6EE),
        warning = Color(0xFFA15C07),
        warningDot = Color(0xFFF59E0B),
        warningSoft = Color(0xFFFDF3E1),
        danger = Color(0xFFB42318),
        dangerFill = Color(0xFFB42318),
        dangerSoft = Color(0xFFFDECEC),
    )

fun WizarrColors.toColorScheme(): ColorScheme {
    val softAccent = accentSoft.compositeOver(surface)
    val softDanger = dangerSoft.compositeOver(surface)
    val hairline = line.compositeOver(surface)
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accentFill,
        onPrimary = onAccentFill,
        primaryContainer = accentFill,
        onPrimaryContainer = onAccentFill,
        inversePrimary = if (isDark) CinemaLight.accentText else CinemaDark.accentText,
        secondary = fg,
        onSecondary = canvas,
        secondaryContainer = surface3,
        onSecondaryContainer = fg,
        tertiary = success,
        onTertiary = canvas,
        tertiaryContainer = softAccent,
        onTertiaryContainer = accentText,
        background = canvas,
        onBackground = fg,
        surface = canvas,
        onSurface = fg,
        surfaceVariant = surface3,
        onSurfaceVariant = fgMuted,
        surfaceTint = Color.Transparent,
        inverseSurface = if (isDark) CinemaLight.surface else CinemaDark.surface2,
        inverseOnSurface = if (isDark) CinemaLight.fg else CinemaDark.fg,
        error = danger,
        onError = if (isDark) canvas else Color.White,
        errorContainer = softDanger,
        onErrorContainer = danger,
        outline = fieldLine,
        outlineVariant = hairline,
        scrim = Color.Black,
        surfaceBright = surface3,
        surfaceDim = canvas,
        surfaceContainerLowest = canvas,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = if (isDark) surface2 else surface,
        surfaceContainerHighest = surface3,
    )
}

fun ColorScheme.toWizarrColors(isDark: Boolean): WizarrColors {
    val base = if (isDark) CinemaDark else CinemaLight
    return base.copy(
        canvas = if (isDark) surface else surfaceContainerLow,
        surface = if (isDark) surfaceContainer else surfaceContainerLowest,
        surface2 = surfaceContainerHigh,
        surface3 = surfaceContainerHighest,
        surface4 = surfaceVariant,
        field = if (isDark) surfaceContainerLowest else surface,
        fieldLine = outline,
        line = outlineVariant.copy(alpha = 0.6f),
        fg = onSurface,
        fgMuted = onSurfaceVariant,
        fgSubtle = onSurfaceVariant,
        accent = primary,
        accentFill = primary,
        onAccentFill = onPrimary,
        accentText = primary,
        accentSoft = primaryContainer,
    )
}
