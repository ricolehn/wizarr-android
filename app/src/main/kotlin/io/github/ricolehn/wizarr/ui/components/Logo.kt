package io.github.ricolehn.wizarr.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.app.LocalLanding
import io.github.ricolehn.wizarr.ui.theme.Motion

val LogoRed = Color(0xFFD03143)

@Composable
fun WizarrLogo(
    size: Dp,
    modifier: Modifier = Modifier,
    background: Color = LogoRed,
    tint: Color = Color.White,
    lift: () -> Float = { 0f },
) {
    Box(modifier.size(size).clip(CircleShape).background(background)) {
        val filter = ColorFilter.tint(tint)
        Image(
            painterResource(R.drawable.wizard_beard),
            contentDescription = null,
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = LOGO_SCALE
                scaleY = LOGO_SCALE
                translationY = lift() * 0.012f * this.size.height
            },
            colorFilter = filter,
        )
        Image(
            painterResource(R.drawable.wizard_hat),
            contentDescription = null,
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = LOGO_SCALE
                scaleY = LOGO_SCALE
                translationY = -lift() * 0.036f * this.size.height
            }.graphicsLayer {
                transformOrigin = TransformOrigin(250f / 1024f, 500f / 1024f)
                rotationZ = -13f * lift()
            },
            colorFilter = filter,
        )
    }
}

@Composable
fun GreetingLogo(size: Dp, greetings: Int, modifier: Modifier = Modifier) {
    val lift = remember { Animatable(0f) }
    val reasons = greetings + (LocalLanding.current?.landings ?: 0)
    var seen by remember { mutableIntStateOf(reasons) }
    LaunchedEffect(reasons) {
        if (reasons == seen) return@LaunchedEffect
        seen = reasons
        lift.greet()
    }
    WizarrLogo(size, modifier) { lift.value }
}

suspend fun Animatable<Float, *>.greet() {
    animateTo(
        0f,
        keyframes {
            durationMillis = 620
            0f at 0 using Motion.Emphasized
            1f at 220 using Motion.Emphasized
            1f at 300 using Motion.Emphasized

            -0.15f at 500 using Motion.Emphasized
        },
    )
}

private const val LOGO_SCALE = (52f / 72f) / (848f / 1024f)
