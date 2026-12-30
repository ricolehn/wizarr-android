package io.github.ricolehn.wizarr.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp

val largeText: Boolean
    @Composable get() = LocalDensity.current.fontScale >= 1.3f

val usualLines: Int
    @Composable get() = if (largeText) 3 else 1

@Composable
fun Words(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified, maxLines: Int = Int.MAX_VALUE) {

    var torn by remember(text) { mutableStateOf(false) }
    Text(
        text,
        modifier,
        color,
        style = if (torn) style.copy(hyphens = Hyphens.Auto) else style,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (!torn && it.tearsWord) torn = true },
    )
}

private val TextLayoutResult.tearsWord: Boolean
    get() {
        val text = layoutInput.text.text
        return (0 until lineCount - 1).any { line ->
            val end = getLineEnd(line)
            end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
        }
    }

fun shrinking(style: TextStyle, smallest: Float = 10f): TextAutoSize =
    TextAutoSize.StepBased(minFontSize = minOf(smallest, style.fontSize.value).sp, maxFontSize = style.fontSize, stepSize = 0.5.sp)

@Composable
fun fitting(text: String, style: TextStyle, room: Dp, apart: Boolean = false): TextStyle {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(text, style, room, apart, density) {
        val width = with(density) { room.toPx() }
        fun needed(style: TextStyle): Int {
            fun of(part: String) = measurer.measure(part, style, softWrap = false, maxLines = 1).size.width
            return if (apart) text.sumOf { of(it.toString()) } else of(text)
        }
        var fits = style
        repeat(4) {
            val needed = needed(fits)
            if (needed <= width) return@remember fits
            fits = fits.copy(fontSize = fits.fontSize * (width / needed * 0.99f))
        }
        fits
    }
}

@Composable
fun FirstFitting(options: List<String>, style: TextStyle, color: Color, modifier: Modifier = Modifier, alignment: Alignment = Alignment.CenterEnd) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier, alignment) {
        val text = options.firstOrNull { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width <= constraints.maxWidth }
        Text(text ?: options.last(), style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
