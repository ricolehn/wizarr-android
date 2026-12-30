package io.github.ricolehn.wizarr.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import coil3.compose.AsyncImage
import coil3.request.transformations
import coil3.size.Size
import coil3.transform.Transformation
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.MediaKind
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.pictures.PictureLoader
import io.github.ricolehn.wizarr.data.pictures.loadBitmap
import io.github.ricolehn.wizarr.data.pictures.request
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun Poster(
    picture: Picture?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    shape: Shape = RoundedCornerShape(10.dp),
    placeholder: Int = R.drawable.ic_movie,
    iconSize: Dp = 28.dp,
) = Poster(rememberSight(picture), modifier, contentDescription, shape, placeholder, iconSize)

@Composable
fun Poster(
    url: String?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    shape: Shape = RoundedCornerShape(10.dp),
    placeholder: Int = R.drawable.ic_movie,
    iconSize: Dp = 28.dp,
) = Poster(rememberSight(url), modifier, contentDescription, shape, placeholder, iconSize)

@Composable
private fun Poster(sight: Sight, modifier: Modifier, contentDescription: String?, shape: Shape, placeholder: Int, iconSize: Dp) {
    val colors = WizarrTheme.colors
    val symbol by rememberSymbol(sight)
    Box(modifier.clip(shape).background(colors.surface3), contentAlignment = Alignment.Center) {
        Glyph(placeholder, modifier = Modifier.graphicsLayer { alpha = symbol }, size = iconSize, tint = colors.fgSubtle)
        Shown(sight, Modifier.fillMaxSize(), contentDescription)
    }
}

@Composable
fun TitlePoster(picture: Picture?, kind: MediaKind, modifier: Modifier = Modifier) {
    Poster(picture, modifier.size(40.dp, if (kind.square) 40.dp else 60.dp), shape = RoundedCornerShape(8.dp), placeholder = kind.icon, iconSize = 20.dp)
}

val MediaKind.square: Boolean
    get() = this == MediaKind.Music || this == MediaKind.Book

@get:DrawableRes
val MediaKind.icon: Int
    get() =
        when (this) {
            MediaKind.Movie -> R.drawable.ic_movie
            MediaKind.Series -> R.drawable.ic_tv
            MediaKind.Music -> R.drawable.ic_music_note
            MediaKind.Book -> R.drawable.ic_menu_book
            MediaKind.Other -> R.drawable.ic_smart_display
        }

private val posterColors = LruCache<String, Color>(64)

@Composable
fun rememberPosterColor(picture: Picture?): State<Color?> {
    val context = LocalContext.current.applicationContext
    val pictures = LocalPictures.current?.pictures
    val name = picture?.name
    return produceState(name?.let(posterColors::get), name, pictures) {
        value =
            if (picture == null || pictures == null) null
            else posterColors.get(picture.name) ?: loadColor(context, picture, pictures)?.also { posterColors.put(picture.name, it) }
    }
}

private suspend fun loadColor(context: Context, picture: Picture, pictures: PictureLoader): Color? {
    val bitmap = picture.loadBitmap(48, context, pictures) ?: return null
    return withContext(Dispatchers.Default) {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        glowOf(pixels)
    }
}

internal fun glowOf(pixels: IntArray): Color? {
    var red = 0.0
    var green = 0.0
    var blue = 0.0
    var total = 0.0
    for (pixel in pixels) {
        val r = (pixel shr 16 and 0xFF) / 255f
        val g = (pixel shr 8 and 0xFF) / 255f
        val b = (pixel and 0xFF) / 255f
        val high = max(r, max(g, b))
        val low = min(r, min(g, b))
        val saturation = if (high == 0f) 0f else (high - low) / high
        val weight = (0.02f + saturation * saturation * high).toDouble()
        red += r * weight
        green += g * weight
        blue += b * weight
        total += weight
    }
    if (total == 0.0) return null
    val r = (red / total).toFloat()
    val g = (green / total).toFloat()
    val b = (blue / total).toFloat()
    val lift = 0.72f / max(r, max(g, max(b, 0.05f)))
    return Color((r * lift).coerceIn(0f, 1f), (g * lift).coerceIn(0f, 1f), (b * lift).coerceIn(0f, 1f))
}

@Composable
fun AmbientGlow(color: Color?, scroll: ScrollState) =
    AmbientGlow(
        color,
        Modifier.fillMaxWidth().height(480.dp).graphicsLayer {
            translationY = -scroll.value * 0.6f
            alpha = (1f - scroll.value / 480.dp.toPx()).coerceIn(0f, 1f)
        },
    )

@Composable
fun AmbientGlow(color: Color?, modifier: Modifier = Modifier) {
    val colors = WizarrTheme.colors
    val strength = if (colors.isDark) 0.34f else 0.22f
    val canvas = colors.canvas
    Crossfade(color, modifier, animationSpec = tween(900), label = "glow") { glow ->
        if (glow != null) {
            Box(
                Modifier.fillMaxSize().drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            0f to glow.copy(alpha = strength),
                            0.55f to glow.copy(alpha = strength * 0.35f),
                            1f to Color.Transparent,
                            center = Offset(size.width * 0.35f, size.height * 0.12f),
                            radius = max(size.width, size.height) * 0.95f,
                        )
                    )

                    drawRect(Brush.verticalGradient(0.3f to Color.Transparent, 1f to canvas))
                }
            )
        }
    }
}

@Composable
fun Backdrop(picture: Picture?, modifier: Modifier = Modifier) {
    val pictures = LocalPictures.current?.pictures
    if (picture == null || pictures == null) return
    val context = LocalContext.current
    val request = remember(picture, pictures) { picture.request(context, pictures).size(44, 66).transformations(SoftBlur).build() }
    AsyncImage(request, null, modifier, contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium)
}

internal object SoftBlur : Transformation() {
    override val cacheKey = "soft-blur"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val width = input.width
        val height = input.height
        var from = IntArray(width * height)
        input.getPixels(from, 0, width, 0, 0, width, height)
        var to = IntArray(width * height)
        repeat(3) {
            blur(from, to, width, height, step = 1, line = width)
            blur(to, from, height, width, step = width, line = 1)
        }
        return createBitmap(width, height).apply { setPixels(from, 0, width, 0, 0, width, height) }
    }

    private fun blur(from: IntArray, to: IntArray, length: Int, lines: Int, step: Int, line: Int) {
        val radius = 3
        for (row in 0 until lines) {
            for (i in 0 until length) {
                var r = 0
                var g = 0
                var b = 0
                for (k in -radius..radius) {
                    val pixel = from[row * line + (i + k).coerceIn(0, length - 1) * step]
                    r += pixel shr 16 and 0xFF
                    g += pixel shr 8 and 0xFF
                    b += pixel and 0xFF
                }
                val n = 2 * radius + 1
                to[row * line + i * step] = (0xFF shl 24) or (r / n shl 16) or (g / n shl 8) or (b / n)
            }
        }
    }
}
