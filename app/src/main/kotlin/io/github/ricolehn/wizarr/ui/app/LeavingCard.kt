package io.github.ricolehn.wizarr.ui.app

import android.os.Build
import android.view.RoundedCorner
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

internal val LocalSwipingBack = staticCompositionLocalOf<State<Boolean>> { mutableStateOf(false) }

@Composable
internal fun LeavingCard(
    scope: AnimatedVisibilityScope,
    isGone: () -> Boolean,

    shrinks: Boolean,
    content: @Composable () -> Unit,
) {
    val swiping by LocalSwipingBack.current
    val transition = scope.transition
    val leaving = transition.targetState == EnterExitState.PostExit
    val arriving = transition.currentState == EnterExitState.PreEnter && transition.targetState == EnterExitState.Visible

    var card by remember { mutableStateOf(false) }
    if (swiping && leaving) card = true else if (!leaving && !transition.isRunning) card = false
    var below by remember { mutableStateOf(false) }
    if (swiping && arriving) below = true else if (!arriving && !transition.isRunning) below = false

    val display = displayCorner()
    val corner by
        transition.animateDp({ Motion.move(SWIPE_MILLIS) }, label = "corner") { state ->
            if (state == EnterExitState.PostExit) maxOf(display, 28.dp) else display
        }
    val lift by transition.animateDp({ Motion.enter(SWIPE_MILLIS / 4) }, label = "lift") { if (it == EnterExitState.PostExit) 24.dp else 0.dp }
    val shade by transition.animateFloat({ Motion.move(SWIPE_MILLIS) }, label = "shade") { if (it == EnterExitState.PreEnter) 1f else 0f }
    val solid by animateFloatAsState(if (card && leaving && isGone()) 0f else 1f, Motion.exit(SWIPE_MILLIS * 2 / 5), label = "solid")
    val colors = WizarrTheme.colors
    val darkest = if (colors.isDark) 0.55f else 0.14f
    Box(
        Modifier.fillMaxSize()

            .then(if (shrinks && leaving) Modifier else Modifier.takesTurns(scope) { usual -> if (card) solid == 0f else usual })
            .graphicsLayer {
                clip = card
                shape = RoundedCornerShape(if (card) corner else 0.dp)
                shadowElevation = if (card) lift.toPx() else 0f
                alpha = if (card) solid else 1f
            }
            .drawWithContent {
                drawContent()
                if (card) drawRoundRect(colors.line, cornerRadius = CornerRadius(corner.toPx()), style = Stroke(1.5.dp.toPx()))

                if (below) drawRect(Color.Black, Offset(-size.width / 4, 0f), Size(size.width * 1.5f, size.height), darkest * shade)
            }
    ) {
        content()
    }
}

@Composable
internal fun Modifier.takesTurns(
    scope: AnimatedVisibilityScope,

    faded: (usual: Boolean) -> Boolean = { it },
): Modifier {
    val transition = scope.transition
    val leaving = transition.targetState == EnterExitState.PostExit

    val ready by transition.animateFloat({ tween(1, FIRST_MOMENT) }, label = "ready") { if (it == EnterExitState.PreEnter) 0f else 1f }
    val usual by transition.animateFloat({ tween(1, FIRST_MOMENT) }, label = "faded") { if (it == EnterExitState.PostExit) 1f else 0f }
    val refuses by rememberUpdatedState { leaving || ready < 1f }
    return graphicsLayer {
            if (leaving && faded(usual == 1f)) {
                clip = true
                shape = Nowhere
            }
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {

                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { if (it.changedToDown() && refuses()) it.consume() }
                }
            }
        }
}

internal const val FIRST_MOMENT = 160

private val Nowhere =
    object : Shape {
        override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Rectangle(Rect.Zero)
    }

internal const val SWIPE_MILLIS = 400

@Composable
private fun displayCorner(): Dp {
    if (Build.VERSION.SDK_INT < 31) return 0.dp
    val corner = LocalView.current.rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)
    return with(LocalDensity.current) { (corner?.radius ?: 0).toDp() }
}
