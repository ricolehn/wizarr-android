package io.github.ricolehn.wizarr.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionDefaults
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SharedTransitionScope.ResizeMode
import androidx.compose.animation.SharedTransitionScope.ResizeMode.Companion.scaleToBounds
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import io.github.ricolehn.wizarr.ui.app.LocalSwipingBack
import io.github.ricolehn.wizarr.ui.app.SWIPE_MILLIS
import io.github.ricolehn.wizarr.ui.theme.Motion

val LocalSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

val LocalStageScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

val LocalSceneScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

private val Travel = BoundsTransform { _, _ -> Motion.move(420) }

private val Follow = BoundsTransform { _, _ -> tween(SWIPE_MILLIS, easing = CubicBezierEasing(0.35f, 0.35f, 0.4f, 1f)) }

private val Stays =
    object : SharedTransitionScope.SharedContentConfig {
        override val SharedTransitionScope.SharedContentState.isEnabled
            get() = false

        override val shouldKeepEnabledForOngoingAnimation = false
    }

@Composable
private fun rememberByFinger(scope: AnimatedVisibilityScope): Boolean {
    val swiping by LocalSwipingBack.current
    var byFinger by remember { mutableStateOf(false) }
    if (swiping) byFinger = true else if (!scope.transition.isRunning) byFinger = false
    return byFinger
}

@Composable
fun Modifier.travels(key: Any, scope: AnimatedVisibilityScope? = LocalSceneScope.current): Modifier {
    val shared = LocalSharedScope.current
    if (shared == null || scope == null) return this
    val byFinger = rememberByFinger(scope)
    return with(shared) {
        val state = rememberSharedContentState(key)

        this@travels.sharedBounds(
            state,
            scope,
            enter = EnterTransition.None,

            exit = if (state.isMatchFound) fadeOut(Motion.exit(120)) else ExitTransition.None,
            boundsTransform = if (byFinger) Follow else Travel,
            resizeMode = scaleToBounds(ContentScale.Fit, Alignment.Center),
        )
    }
}

@Composable
fun Modifier.morphs(
    key: Any,
    scope: AnimatedVisibilityScope? = LocalSceneScope.current,
    shape: Shape = RectangleShape,
    enter: EnterTransition = fadeIn(Motion.enter(220)),
    exit: ExitTransition = fadeOut(Motion.exit(160)),
    resize: ResizeMode = scaleToBounds(ContentScale.Fit, Alignment.CenterStart),
): Modifier {
    val shared = LocalSharedScope.current
    if (shared == null || scope == null) return this
    val stays = rememberByFinger(scope)
    return with(shared) {
        val state = rememberSharedContentState(key, if (stays) Stays else SharedTransitionDefaults.SharedContentConfig)
        val clip = remember(shape) { OverlayClip(shape) }
        this@morphs.sharedBounds(
            state,
            scope,
            enter = if (stays) EnterTransition.None else enter,
            exit = if (stays) ExitTransition.None else exit,
            boundsTransform = Travel,
            resizeMode = resize,
            clipInOverlayDuringTransition = clip,
        )
    }
}
