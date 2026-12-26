package io.github.ricolehn.wizarr.ui.connect

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.ui.components.Poster
import io.github.ricolehn.wizarr.ui.theme.LocalReducedMotion
import io.github.ricolehn.wizarr.ui.theme.Motion
import kotlin.math.ceil
import kotlin.math.max
import kotlinx.coroutines.delay

private val Gap = 12.dp
private const val DRIFT = 11f

@Composable
fun PosterWall(posters: List<String>, modifier: Modifier = Modifier, poster: Dp = 118.dp) {
    if (posters.isEmpty()) return
    val still = LocalReducedMotion.current
    var time by remember { mutableLongStateOf(0) }
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (true) {
            withFrameMillis {

                time += (it - last).coerceIn(0, 64)
                last = it
            }
        }
    }
    BoxWithConstraints(modifier.clipToBounds().clearAndSetSemantics {}, contentAlignment = Alignment.Center) {

        val width = maxWidth * 1.25f + maxHeight * 0.16f
        val height = maxHeight * 1.12f + maxWidth * 0.16f
        val columns = ceil(width / (poster + Gap)).toInt()
        val tall = poster * 1.5f

        val turns = (posters.size / 4).coerceIn(1, 3)
        val own = posters.size / turns

        val loop = own * max(1, ceil(height / (tall + Gap) / own).toInt())
        Row(
            Modifier.requiredWidth(width).requiredHeight(height).graphicsLayer { rotationZ = -8f },
            horizontalArrangement = Arrangement.spacedBy(Gap),
        ) {
            repeat(columns) { column ->
                Column(
                    Modifier.width(poster)
                        .wrapContentSize(Alignment.TopStart, unbounded = true)
                        .graphicsLayer {
                            val length = (tall + Gap).toPx() * loop
                            val moved = time / 1000f * DRIFT.dp.toPx() * (1f + (column % 3) * 0.18f) + column * 0.37f * length
                            val offset = moved % length
                            translationY = if (column % 2 == 0) -offset else offset - length
                        },
                    verticalArrangement = Arrangement.spacedBy(Gap),
                ) {
                    repeat(loop * 2) { row ->
                        val url = posters[row % own * turns + column % turns]
                        TurningPoster(url, turnAfter = (column * 2 + row % loop) * 42, Modifier.width(poster).height(tall))
                    }
                }
            }
        }
    }
}

@Composable
private fun TurningPoster(url: String, turnAfter: Int, modifier: Modifier) {
    var shown by remember { mutableStateOf(url) }
    val turn = remember { Animatable(0f) }
    LaunchedEffect(url) {
        if (url == shown) return@LaunchedEffect
        delay(turnAfter.toLong())
        turn.animateTo(90f, tween(170, easing = Motion.Accelerate))
        shown = url
        turn.snapTo(-90f)
        turn.animateTo(0f, tween(330, easing = Motion.Decelerate))
    }
    Poster(
        shown,
        modifier.graphicsLayer {
            rotationY = turn.value
            cameraDistance = 14f * density
        },
        shape = RoundedCornerShape(12.dp),
    )
}
