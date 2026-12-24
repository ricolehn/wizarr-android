package io.github.ricolehn.wizarr.ui.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.ricolehn.wizarr.ui.components.LogoRed
import io.github.ricolehn.wizarr.ui.components.WizarrLogo
import io.github.ricolehn.wizarr.ui.theme.LocalReducedMotion
import io.github.ricolehn.wizarr.ui.theme.Motion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

@Stable
class Landing {
    internal var from by mutableStateOf<Offset?>(null)
        private set

    internal var place by mutableStateOf<Rect?>(null)

    var landings by mutableIntStateOf(0)
        private set

    private var takeOver: () -> Unit = {}

    fun begin(from: Offset, takeOver: () -> Unit) {
        this.takeOver = takeOver
        this.from = from
    }

    internal fun takeOver() = takeOver.invoke()

    internal fun land() {
        from = null
        landings++
    }
}

val LocalLanding = staticCompositionLocalOf<Landing?> { null }

@Composable
fun LandingHost(landing: Landing, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLanding provides landing) {
        Box(Modifier.fillMaxSize()) {
            content()
            landing.from?.let { Flight(it, landing) }
        }
    }
}

@Composable
fun Modifier.landing(): Modifier {
    val landing = LocalLanding.current ?: return this
    return onGloballyPositioned { landing.place = it.boundsInWindow() }
        .graphicsLayer { alpha = if (landing.from == null) 1f else 0f }
}

private val SPLASH_SIZE = 160.dp
private const val FLIGHT_MILLIS = 560
private const val WAIT_MILLIS = 400L

@Composable
private fun Flight(from: Offset, landing: Landing) {
    val reducedMotion = LocalReducedMotion.current
    val progress = remember { Animatable(0f) }
    LaunchedEffect(landing) {
        // Wait two frames so the overlay is drawn before dismissing the system splash screen.
        repeat(2) { withFrameNanos {} }
        landing.takeOver()
        if (!reducedMotion) {
            withTimeoutOrNull(WAIT_MILLIS) { snapshotFlow { landing.place }.first { it != null } }
            progress.animateTo(1f, tween(FLIGHT_MILLIS, easing = LinearEasing))
        }
        landing.land()
    }
    WizarrLogo(
        SPLASH_SIZE,
        Modifier.graphicsLayer {
            val t = progress.value
            val place = landing.place
            val side = Motion.Emphasized.transform(t)
            val up = Motion.Decelerate.transform(t)
            val target = place?.center ?: from
            val scale = if (place != null) lerp(1f, place.width / size.width, side) else lerp(1f, 0.7f, side)
            translationX = lerp(from.x, target.x, side) - size.width / 2
            translationY = lerp(from.y, target.y, up) - size.height / 2
            scaleX = scale
            scaleY = scale
            alpha = if (place != null) 1f else 1f - side
        }.drawBehind { drawCircle(LogoRed, radius = size.minDimension / 2f) },
        background = Color.Transparent,
    )
}
