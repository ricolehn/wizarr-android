package io.github.ricolehn.wizarr.ui.app

import android.os.Build
import android.view.RoundedCorner
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import io.github.ricolehn.wizarr.ui.components.rememberReturning
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import kotlinx.coroutines.launch

internal val LocalSwipingBack = staticCompositionLocalOf<State<Boolean>> { mutableStateOf(false) }

internal class ButtonPlace {
    var coordinates: LayoutCoordinates? = null
}

internal val LocalButtonPlace = staticCompositionLocalOf { ButtonPlace() }

@Composable
internal fun LeavingCard(
    scope: AnimatedVisibilityScope,
    isGone: () -> Boolean,

    isCovered: () -> Boolean,

    home: ButtonPlace?,
    content: @Composable () -> Unit,
) {
    val swiping by LocalSwipingBack.current
    val transition = scope.transition
    val leaving = transition.targetState == EnterExitState.PostExit
    val returning = rememberReturning()
    val grows = remember { home != null && !returning && transition.currentState == EnterExitState.PreEnter }

    var card by remember { mutableStateOf(grows) }
    if (leaving && (swiping || home != null && isGone())) card = true
    else if (!leaving && transition.currentState == EnterExitState.Visible && !transition.isRunning) card = false

    val millis = if (home == null) SWIPE_MILLIS else HOMING_MILLIS
    val opening = if (home == null) SWIPE_MILLIS else GLIDE_MILLIS
    fun Transition.Segment<EnterExitState>.span() = if (initialState == EnterExitState.PreEnter) opening else millis
    val display = displayCorner()
    val corner by transition.animateDp({ Motion.move(span()) }, label = "corner") { if (it == EnterExitState.Visible) display else maxOf(display, 28.dp) }
    val lift by
        transition.animateFloat({ if (initialState == EnterExitState.PreEnter) Motion.exit(opening) else Motion.enter(millis / 4) }, label = "lift") {
            if (it == EnterExitState.Visible) 0f else 1f
        }
    val shade by transition.animateFloat({ Motion.move(span()) }, label = "shade") { if (it == EnterExitState.Visible) 1f else 0f }
    val come by transition.animateFloat({ tween(span(), easing = LinearEasing) }, label = "come") { if (it == EnterExitState.PreEnter) 0f else 1f }
    val passed by transition.animateFloat({ tween(span(), easing = LinearEasing) }, label = "passed") { if (it == EnterExitState.PostExit) 1f else 0f }

    val leaves = card && isGone()
    val glide = remember { Animatable(if (grows) 1f else 0f) }
    val solid = remember { Animatable(if (grows) 0f else 1f) }
    LaunchedEffect(leaves) {
        val longest = if (home == null) FADE_MILLIS else GLIDE_MILLIS
        val left = if (leaving) transition.totalDurationNanos / 1_000_000 - passed * millis else come * opening
        val time = if (leaves) left.toInt().coerceIn(1, longest) else longest
        if (home != null) launch { glide.animateTo(if (leaves) 1f else 0f, Motion.move(time)) }
        when {
            !leaves -> solid.animateTo(1f, Motion.enter(time / 4))
            home == null -> solid.animateTo(0f, Motion.exit(time))
            else -> solid.animateTo(0f, tween(time / 3, time / 2))
        }
    }

    var here by remember { mutableStateOf<LayoutCoordinates?>(null) }
    fun Density.cut(size: Size): Cut {
        val page = Rect(Offset.Zero, size)
        val button = home?.coordinates?.takeIf { glide.value > 0f && it.isAttached }?.let { here?.localBoundingBoxOf(it, clipBounds = false) }
        return Cut(if (button == null) page else lerp(page, button, glide.value), size.width, lerp(corner, ButtonCorner, glide.value).toPx())
    }
    val colors = WizarrTheme.colors
    val darkest = if (colors.isDark) 0.55f else 0.14f
    Box(
        Modifier.fillMaxSize()

            .drawBehind {
                val dark = darkest * shade * (1f - glide.value) * solid.value
                if (card) drawRect(Color.Black, Offset(-size.width / 2, -size.height / 2), size * 2f, dark)
            }
            .takesTurns(scope) { faded ->
                when {
                    !card -> if (faded && !isCovered()) Rect.Zero else null
                    solid.value == 0f -> Rect.Zero
                    leaves && home != null -> cut(size).place.inflate(48.dp.toPx())
                    else -> null
                }
            }
            .onPlaced { here = it }
            .graphicsLayer {
                if (!card) return@graphicsLayer
                val cut = cut(size)
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = cut.scale
                scaleY = cut.scale
                translationX = cut.place.left
                translationY = cut.place.top
                clip = true
                shape = cut
                shadowElevation = 24.dp.toPx() * lift * (1f - glide.value) * solid.value
                alpha = solid.value
            }
            .drawWithContent {
                drawContent()
                if (card) {
                    val outline = cut(size).outline
                    drawRoundRect(colors.line, size = outline.size, cornerRadius = outline.topLeftCornerRadius, alpha = lift, style = Stroke(1.5.dp.toPx()))
                }
            }
            .graphicsLayer()
    ) {
        content()
    }
}

private class Cut(val place: Rect, width: Float, corner: Float) : Shape {
    val scale = place.width / width
    val outline = RoundRect(0f, 0f, width, place.height / scale, CornerRadius(corner / scale))

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Rounded(outline)
}

private val RoundRect.size
    get() = Size(width, height)

@Composable
internal fun Modifier.takesTurns(
    scope: AnimatedVisibilityScope,

    remains: GraphicsLayerScope.(faded: Boolean) -> Rect? = { faded -> if (faded) Rect.Zero else null },
): Modifier {
    val transition = scope.transition
    val leaving = transition.targetState == EnterExitState.PostExit

    val ready by transition.animateFloat({ tween(1, FIRST_MOMENT) }, label = "ready") { if (it == EnterExitState.PreEnter) 0f else 1f }
    val usual by transition.animateFloat({ tween(1, FIRST_MOMENT) }, label = "faded") { if (it == EnterExitState.PostExit) 1f else 0f }
    val refuses by rememberUpdatedState { leaving || ready < 1f }
    return graphicsLayer {
            val area = if (leaving) remains(usual == 1f) else null
            if (area != null) {
                clip = true
                shape = Area(area)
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

private data class Area(val rect: Rect) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Rectangle(rect)
}

internal const val SWIPE_MILLIS = 400

internal const val HOMING_MILLIS = 800

private const val GLIDE_MILLIS = 380

private const val FADE_MILLIS = 160

private val ButtonCorner = 16.dp

@Composable
private fun displayCorner(): Dp {
    if (Build.VERSION.SDK_INT < 31) return 0.dp
    val corner = LocalView.current.rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)
    return with(LocalDensity.current) { (corner?.radius ?: 0).toDp() }
}
