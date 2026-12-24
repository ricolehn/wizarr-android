package io.github.ricolehn.wizarr.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.PersonStatus
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.model.ServerType
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.time.Duration
import java.time.Instant

@Composable
fun PersonAvatar(person: Person, now: Instant, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val status = person.status(now)
    Avatar(
        name = person.name,
        photo = person.photo,
        modifier = modifier,
        size = size,
        ring = person.expires?.let { remaining(person.joined, it, now) },
        tone =
            when (status) {
                PersonStatus.Active -> Tone.Success
                PersonStatus.Expiring -> Tone.Warning
                PersonStatus.Expired -> Tone.Danger
                PersonStatus.Disabled -> Tone.Neutral
            },
        faded = status == PersonStatus.Disabled || status == PersonStatus.Expired,
    )
}

internal fun remaining(joined: Instant?, expires: Instant, now: Instant): Float {
    val start = joined?.takeIf { it.isBefore(expires) } ?: now
    val whole = Duration.between(start, expires).seconds.coerceAtLeast(1)
    val left = Duration.between(now, expires).seconds
    return if (left <= 0) 0f else (left.toFloat() / whole).coerceIn(0.04f, 1f)
}

@Composable
fun Avatar(
    name: String,
    modifier: Modifier = Modifier,
    photo: Picture? = null,
    size: Dp = 44.dp,
    ring: Float? = null,
    tone: Tone = Tone.Success,
    faded: Boolean = false,
) {
    val colors = WizarrTheme.colors
    val stroke = if (size > 60.dp) 4.dp else 2.5.dp
    val gap = if (size > 60.dp) 4.dp else 2.5.dp
    val sweep by animateFloatAsState(ring ?: 0f, MaterialTheme.motionScheme.slowSpatialSpec(), label = "time left")
    val track by animateFloatAsState(if (ring == null) 0f else 1f, MaterialTheme.motionScheme.slowEffectsSpec(), label = "ring")
    val ringColor by animateColorAsState(tone.dot, MaterialTheme.motionScheme.slowEffectsSpec(), label = "ring colour")
    val trackColor = colors.surface4
    Box(
        modifier.size(size).drawBehind {
            if (track <= 0f) return@drawBehind
            val width = stroke.toPx()
            val inset = Offset(width / 2, width / 2)
            val arc = Size(this.size.width - width, this.size.height - width)
            drawArc(trackColor, 0f, 360f, false, inset, arc, alpha = track, style = Stroke(width))
            if (sweep > 0.001f) {
                drawArc(ringColor, -90f, 360f * sweep.coerceIn(0f, 1f), false, inset, arc, alpha = track, style = Stroke(width, cap = StrokeCap.Round))
            }
        },
        contentAlignment = Alignment.Center,
    ) {

        Face(name, photo, Modifier.padding((stroke + gap) * track.coerceIn(0f, 1f)), size, faded)
    }
}

@Composable
fun Face(name: String, photo: Picture?, modifier: Modifier = Modifier, size: Dp = 20.dp, faded: Boolean = false) {
    val colors = WizarrTheme.colors
    val sight = rememberSight(photo)
    val letter by rememberLetter(sight)
    Box(modifier.size(size).clip(CircleShape).background(colors.surface3), contentAlignment = Alignment.Center) {
        Text(
            name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?",

            Modifier.graphicsLayer { alpha = letter }.clearAndSetSemantics {},
            color = if (faded) colors.fgSubtle else colors.fg,

            fontSize = with(LocalDensity.current) { (size * if (size < 30.dp) 0.52f else 0.36f).toSp() },
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium.copy(lineHeight = TextUnit.Unspecified),
        )
        Shown(sight, Modifier.fillMaxSize().graphicsLayer { if (faded) alpha = 0.7f }, colorFilter = if (faded) Grey else null)
    }
}

private val Grey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@get:DrawableRes
val ServerType.mark: Int?
    get() =
        when (this) {
            ServerType.Plex -> R.drawable.server_plex
            ServerType.Jellyfin -> R.drawable.server_jellyfin
            ServerType.Emby -> R.drawable.server_emby
            ServerType.Audiobookshelf -> R.drawable.server_audiobookshelf
            ServerType.CalibreWeb -> R.drawable.server_cwng
            else -> null
        }

val ServerType.brand: Color
    get() =
        when (this) {
            ServerType.Plex -> Color(0xFFE5A00D)
            ServerType.Jellyfin -> Color(0xFFAA5CC3)
            ServerType.Emby -> Color(0xFF52B54B)
            ServerType.Audiobookshelf -> Color(0xFFCD9D49)
            ServerType.CalibreWeb -> Color(0xFFE0902A)
            ServerType.Komga -> Color(0xFF3B82C4)
            ServerType.Kavita -> Color(0xFF4AC694)
            ServerType.Romm -> Color(0xFF8B74E8)
            ServerType.Navidrome -> Color(0xFF3D9BE9)
            else -> Color(0xFF8D96A7)
        }

@Composable
fun ServerTile(type: ServerType, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val colors = WizarrTheme.colors
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(colors.surface)
            .background(type.brand.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        val mark = type.mark
        if (mark != null) {
            Glyph(mark, size = size * 0.54f, tint = type.brand)
        } else {
            Text(
                type.label.first().toString(),
                Modifier.clearAndSetSemantics {},
                color = colors.fg,
                fontSize = with(LocalDensity.current) { (size * 0.42f).toSp() },
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                lineHeight = TextUnit.Unspecified,
            )
        }
    }
}
