package io.github.ricolehn.wizarr.ui.app

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import io.github.ricolehn.wizarr.ui.theme.LocalReducedMotion
import io.github.ricolehn.wizarr.ui.theme.Motion
import kotlin.math.hypot
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Stable
class Reveal(internal val layer: GraphicsLayer, private val scope: CoroutineScope) {

    internal var look by mutableStateOf<Any?>(null)
    internal var still = false
    internal var recording by mutableStateOf(false)
    internal var old by mutableStateOf<ImageBitmap?>(null)
    internal var origin by mutableStateOf(Offset.Zero)
    internal val progress = Animatable(0f)

    fun play(from: Offset, change: suspend () -> Unit) {
        scope.launch {
            if (still || old != null || recording) {
                change()
                return@launch
            }
            val before = look
            try {
                recording = true
                repeat(2) { withFrameNanos {} }
                recording = false

                if (layer.size.width == 0 || layer.size.height == 0) {
                    change()
                    return@launch
                }
                old = layer.toImageBitmap()
                origin = from
                progress.snapTo(0f)
                change()
                withTimeoutOrNull(WAIT_MILLIS) { snapshotFlow { look }.first { it != before } }

                withFrameNanos {}
                progress.animateTo(1f, Motion.move(560))
            } finally {
                recording = false
                old = null
            }
        }
    }

    private companion object {
        const val WAIT_MILLIS = 700L
    }
}

val LocalReveal = staticCompositionLocalOf<Reveal?> { null }

@Composable
fun RevealHost(look: Any, content: @Composable () -> Unit) {
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val still = LocalReducedMotion.current
    val reveal = remember { Reveal(layer, scope) }
    SideEffect {
        reveal.look = look
        reveal.still = still
    }
    Box(
        Modifier.fillMaxSize().drawWithContent {
            if (reveal.recording) {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            } else {
                drawContent()
            }
        }
    ) {
        CompositionLocalProvider(LocalReveal provides reveal, content = content)
        val picture = reveal.old
        if (picture != null) {
            val hole = remember { Path() }
            Canvas(Modifier.fillMaxSize()) {
                val from = reveal.origin
                val radius = reveal.progress.value * farthest(from, size)
                hole.rewind()
                hole.addOval(Rect(from, radius))
                clipPath(hole, ClipOp.Difference) { drawImage(picture) }
            }
        }
    }
}

private fun farthest(from: Offset, size: Size): Float = hypot(max(from.x, size.width - from.x), max(from.y, size.height - from.y))
