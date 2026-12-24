package io.github.ricolehn.wizarr.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder

@Immutable
class QrMatrix(val size: Int, private val dark: BooleanArray) {
    operator fun get(x: Int, y: Int): Boolean = x in 0 until size && y in 0 until size && dark[y * size + x]

    fun inFinder(x: Int, y: Int): Boolean = (x < 7 && y < 7) || (x >= size - 7 && y < 7) || (x < 7 && y >= size - 7)

    companion object {
        fun of(text: String): QrMatrix {
            val code = Encoder.encode(text, ErrorCorrectionLevel.M, mapOf(EncodeHintType.CHARACTER_SET to "UTF-8"))
            val matrix = code.matrix
            return QrMatrix(matrix.width, BooleanArray(matrix.width * matrix.height) { matrix.get(it % matrix.width, it / matrix.width).toInt() == 1 })
        }
    }
}

@Composable
fun QrCode(text: String, modifier: Modifier = Modifier, ink: Color = Color(0xFF10131A), progress: () -> Float = { 1f }) {
    val matrix = remember(text) { QrMatrix.of(text) }
    val finished = remember(matrix) { FinishedPath() }
    Canvas(modifier.aspectRatio(1f)) {
        val now = progress()
        if (now >= 1f) finished.of(matrix, size.width).forEach { drawPath(it, ink) } else printing(matrix, ink, now)
    }
}

private class FinishedPath {
    private var width = -1f
    private var paths = emptyList<Path>()

    fun of(matrix: QrMatrix, width: Float): List<Path> {
        if (this.width != width) {
            this.width = width
            val unit = width / matrix.size
            paths = listOf(modules(matrix, unit), finders(matrix, unit))
        }
        return paths
    }
}

private fun modules(matrix: QrMatrix, unit: Float) = Path().apply {
    for (y in 0 until matrix.size) for (x in 0 until matrix.size) {
        if (matrix[x, y] && !matrix.inFinder(x, y)) addRoundRect(module(matrix, x, y, unit))
    }
}

private fun finders(matrix: QrMatrix, unit: Float) = Path().apply {
    fillType = PathFillType.EvenOdd
    val far = (matrix.size - 7) * unit
    listOf(Offset.Zero, Offset(far, 0f), Offset(0f, far)).forEach { corner -> finder(corner, unit, 1f) }
}

private fun module(matrix: QrMatrix, x: Int, y: Int, unit: Float): RoundRect {
    val up = matrix[x, y - 1]
    val down = matrix[x, y + 1]
    val left = matrix[x - 1, y]
    val right = matrix[x + 1, y]
    val round = CornerRadius(unit * 0.46f)
    val none = CornerRadius.Zero

    val bleed = unit * 0.08f
    return RoundRect(
        Rect(
            x * unit,
            y * unit,
            (x + 1) * unit + if (right) bleed else 0f,
            (y + 1) * unit + if (down) bleed else 0f,
        ),
        topLeft = if (up || left) none else round,
        topRight = if (up || right) none else round,
        bottomRight = if (down || right) none else round,
        bottomLeft = if (down || left) none else round,
    )
}

private fun Path.finder(corner: Offset, unit: Float, scale: Float) {
    fun ring(modules: Float, radius: Float) {
        val side = modules * unit * scale
        val center = Offset(corner.x + 3.5f * unit, corner.y + 3.5f * unit)
        addRoundRect(RoundRect(Rect(Offset(center.x - side / 2, center.y - side / 2), Size(side, side)), CornerRadius(radius * unit * scale)))
    }
    ring(7f, 2.1f)
    ring(5f, 1.35f)
    ring(3f, 0.95f)
}

private fun DrawScope.printing(matrix: QrMatrix, ink: Color, progress: Float) {
    val unit = size.width / matrix.size
    val diagonal = (matrix.size * 2).toFloat()

    fun local(x: Int, y: Int): Float {
        val start = (x + y) / diagonal * 0.75f
        val t = ((progress - start) / 0.25f).coerceIn(0f, 1f)
        return if (t <= 0f) 0f else 1f - (1f - t) * (1f - t)
    }
    for (y in 0 until matrix.size) for (x in 0 until matrix.size) {
        if (!matrix[x, y] || matrix.inFinder(x, y)) continue
        val t = local(x, y)
        if (t <= 0f) continue
        val side = unit * t
        drawRoundRect(
            ink,
            Offset(x * unit + (unit - side) / 2, y * unit + (unit - side) / 2),
            Size(side, side),
            CornerRadius(side * (0.5f - 0.3f * t)),
        )
    }
    val far = matrix.size - 7
    listOf(0 to 0, far to 0, 0 to far).forEach { (x, y) ->
        val t = local(x + 3, y + 3)
        if (t > 0f) {
            val path = Path().apply { fillType = PathFillType.EvenOdd }
            path.finder(Offset(x * unit, y * unit), unit, 0.6f + 0.4f * t)
            drawPath(path, ink, alpha = t)
        }
    }
}
