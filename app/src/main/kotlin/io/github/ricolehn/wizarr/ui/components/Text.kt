package io.github.ricolehn.wizarr.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.ui.theme.Motion

@Composable
@Suppress("ModifierParameter")
fun Glyph(
    @DrawableRes icon: Int,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
) {
    Icon(painterResource(icon), contentDescription, modifier.size(size), tint)
}

@Composable
fun FillingGlyph(@DrawableRes outline: Int, @DrawableRes filled: Int, selected: Boolean, contentDescription: String?) {
    val fill by
        animateFloatAsState(
            if (selected) 1f else 0f,
            MaterialTheme.motionScheme.defaultEffectsSpec(),
            label = "nav fill",
        )
    Box(
        Modifier.graphicsLayer {

            val pulse = 1f + 0.12f * fill * (1f - fill) * 4f
            scaleX = pulse
            scaleY = pulse
        }
    ) {
        Glyph(outline, contentDescription)
        Glyph(
            filled,
            modifier =
                Modifier.drawWithContent {
                    if (fill <= 0f) return@drawWithContent
                    val circle = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, size.maxDimension * 0.75f * fill)) }
                    clipPath(circle) { this@drawWithContent.drawContent() }
                },
        )
    }
}

@Composable
fun RollingNumber(
    value: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    format: (Int) -> String = { it.toString() },
) {
    val text = format(value)
    RollingText(text, value, modifier, style, color)
}

@Composable
fun RollingText(
    text: String,
    order: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,

    rolls: Boolean = true,
) {
    val rolling by rememberUpdatedState(rolls)
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {

        text.forEachIndexed { index, char ->
            key(text.length - index) {
                AnimatedContent(
                    targetState = char to order,
                    transitionSpec = {
                        if (!rolling) return@AnimatedContent (EnterTransition.None togetherWith ExitTransition.None).using(null)
                        val direction = if (targetState.second >= initialState.second) 1 else -1
                        val delay = (text.length - 1 - index).coerceAtMost(4) * 22
                        (slideInVertically(Motion.enter(360, delay)) { direction * it * 2 / 3 } + fadeIn(Motion.enter(240, delay)))
                            .togetherWith(slideOutVertically(Motion.exit(180, delay)) { -direction * it / 2 } + fadeOut(Motion.exit(120, delay)))
                            .using(SizeTransform(clip = false))
                    },
                    contentKey = { it.first },
                    modifier = Modifier.clipToBounds(),
                    label = "digit",
                ) { (shown, _) ->
                    Text(shown.toString(), style = style, color = color, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
