package io.github.ricolehn.wizarr.ui.theme

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LocalWizarrColors = staticCompositionLocalOf { CinemaDark }

private val WizarrShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        largeIncreased = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(24.dp),
        extraLargeIncreased = RoundedCornerShape(28.dp),
        extraExtraLarge = RoundedCornerShape(40.dp),
    )

object WizarrTheme {
    val colors: WizarrColors
        @Composable @ReadOnlyComposable get() = LocalWizarrColors.current
}

@get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
val supportsDynamicColor: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
fun WizarrTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val useDynamic = dynamicColor && supportsDynamicColor
    val (scheme, colors) =
        remember(darkTheme, useDynamic, context) {
            if (useDynamic) {
                val dynamic = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                dynamic to dynamic.toWizarrColors(darkTheme)
            } else {
                val cinema = if (darkTheme) CinemaDark else CinemaLight
                cinema.toColorScheme() to cinema
            }
        }
    CompositionLocalProvider(
        LocalWizarrColors provides colors,

        LocalContentColor provides colors.fg,
        LocalReducedMotion provides rememberReducedMotion().value,
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            shapes = WizarrShapes,
            typography = WizarrTypography,
            content = content,
        )
    }
}
