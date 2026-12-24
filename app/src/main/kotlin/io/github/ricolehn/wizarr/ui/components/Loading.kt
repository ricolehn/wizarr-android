package io.github.ricolehn.wizarr.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.ui.theme.LocalReducedMotion
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

@Stable
private class Sweep {
    var bones by mutableIntStateOf(0)
    var phase by mutableFloatStateOf(0f)
}

private val LocalSweep = compositionLocalOf { Sweep() }

@Composable
fun Shimmer(content: @Composable () -> Unit) {
    val sweep = remember { Sweep() }
    if (sweep.bones > 0 && !LocalReducedMotion.current) {
        LaunchedEffect(sweep) {
            animate(0f, 1f, animationSpec = infiniteRepeatable(tween(1300, delayMillis = 200, easing = LinearEasing), RepeatMode.Restart)) { value, _ ->
                sweep.phase = value
            }
        }
    }
    CompositionLocalProvider(LocalSweep provides sweep, content = content)
}

@Composable
fun Bone(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(8.dp)) {
    val colors = WizarrTheme.colors
    val sweep = LocalSweep.current
    DisposableEffect(sweep) {
        sweep.bones++
        onDispose { sweep.bones-- }
    }
    val base = colors.surface3
    val light = colors.surface4
    Box(
        modifier.clip(shape).clearAndSetSemantics {}.drawBehind {
            drawRect(base)
            val width = 420.dp.toPx()
            val x = -width + sweep.phase * (width * 3)
            drawRect(
                Brush.linearGradient(
                    listOf(light.copy(alpha = 0f), light, light.copy(alpha = 0f)),
                    start = Offset(x, 0f),
                    end = Offset(x + width, width * 0.3f),
                )
            )
        }
    )
}

@Composable
fun <S> Arriving(state: S, modifier: Modifier = Modifier, content: @Composable (S) -> Unit) {
    AnimatedContent(
        state,
        modifier,
        transitionSpec = {

            fadeIn(Motion.enter(240, 80)) togetherWith fadeOut(Motion.exit(160)) using
                SizeTransform(clip = false) { _, _ -> Motion.move(240) }
        },
        label = "arriving",
    ) {
        content(it)
    }
}

@Composable
@Suppress("ModifierFactoryExtensionFunction")
fun LazyItemScope.itemMotion(): Modifier =
    Modifier.animateItem(
        fadeInSpec = Motion.enter(220, 60),
        placementSpec = Motion.glide(),
        fadeOutSpec = Motion.exit(110),
    )

@Composable
fun BoneRow(modifier: Modifier = Modifier, avatar: Dp = 44.dp, poster: Boolean = false) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (poster) Bone(Modifier.size(40.dp, 60.dp)) else Bone(Modifier.size(avatar), CircleShape)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Bone(Modifier.fillMaxWidth(0.45f).height(16.dp))
            Bone(Modifier.fillMaxWidth(0.7f).height(12.dp))
        }
    }
}

@Composable
fun Notice(
    title: String,
    modifier: Modifier = Modifier,
    text: String? = null,
    art: @Composable () -> Unit = {},
    actions: @Composable () -> Unit = {},
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        art()
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (text != null) {
            Text(
                text,
                Modifier.widthIn(max = 420.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = WizarrTheme.colors.fgMuted,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(8.dp))
        actions()
    }
}
