package io.github.ricolehn.wizarr.ui.home

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.NowPlaying
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.PlayMethod
import io.github.ricolehn.wizarr.data.model.PlayState
import io.github.ricolehn.wizarr.ui.app.LocalRoute
import io.github.ricolehn.wizarr.ui.app.LocalTab
import io.github.ricolehn.wizarr.ui.components.Backdrop
import io.github.ricolehn.wizarr.ui.components.CinemaCard
import io.github.ricolehn.wizarr.ui.components.Face
import io.github.ricolehn.wizarr.ui.components.FirstFitting
import io.github.ricolehn.wizarr.ui.components.GlyphTile
import io.github.ricolehn.wizarr.ui.components.Poster
import io.github.ricolehn.wizarr.ui.components.ServerTile
import io.github.ricolehn.wizarr.ui.components.StatusPill
import io.github.ricolehn.wizarr.ui.components.Tone
import io.github.ricolehn.wizarr.ui.components.largeText
import io.github.ricolehn.wizarr.ui.components.softEnds
import io.github.ricolehn.wizarr.ui.components.travels
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.people.Directory
import io.github.ricolehn.wizarr.ui.playback.posterKey
import io.github.ricolehn.wizarr.ui.theme.LocalReducedMotion
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.TabularFigures
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import kotlinx.coroutines.delay

@Composable
fun LiveDot(active: Boolean, modifier: Modifier = Modifier) {
    val color = if (active) WizarrTheme.colors.successDot else WizarrTheme.colors.fgSubtle
    val pulse =
        if (active && !LocalReducedMotion.current) {
            rememberInfiniteTransition(label = "live")
                .animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = Motion.Decelerate), RepeatMode.Restart), label = "live")
        } else null
    Box(
        modifier.size(10.dp).drawBehind {
            pulse?.value?.let { drawCircle(color, size.minDimension / 2 * (0.8f + it * 1.3f), alpha = 0.45f * (1f - it)) }
            drawCircle(color, size.minDimension / 2 * 0.8f)
        }
    )
}

@Composable
fun NowPlayingRow(
    sessions: List<NowPlaying>,
    people: Directory,
    state: LazyListState,
    edge: Dp,
    onOpen: (NowPlaying) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {

        val full = maxWidth - edge * 2
        val card = if (sessions.size == 1) full else (full - 28.dp).coerceAtMost(360.dp)
        LazyRow(
            Modifier.softEnds(state),
            state,
            contentPadding = PaddingValues(horizontal = edge),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            flingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Start),
        ) {
            items(sessions, key = { it.id }, contentType = { "session" }) { session ->
                NowPlayingCard(
                    session,
                    people.named(session.person),
                    onClick = { onOpen(session) },
                    Modifier.width(card)
                        .animateItem(
                            fadeInSpec = Motion.enter(320),
                            placementSpec = Motion.glide(),
                            fadeOutSpec = Motion.exit(180),
                        ),
                )
            }
        }
    }
}

@Composable
private fun NowPlayingCard(session: NowPlaying, viewer: Person?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = WizarrTheme.colors
    val position = rememberPosition(session)
    val format = format
    val name = viewer?.name ?: session.person
    val person = name ?: stringResource(R.string.now_playing_somebody)
    val type = MaterialTheme.typography

    val room = with(LocalDensity.current) { (type.titleMedium.lineHeight.toPx() * 2 + type.bodyMedium.lineHeight.toPx() + type.bodySmall.lineHeight.toPx() + type.labelMedium.lineHeight.toPx()).toDp() }
    val description =
        stringResource(
            R.string.now_playing_description,
            person,
            session.title,
            session.device ?: session.serverType.label,
            format.clock(position),
            format.clock(session.durationMs),
        )
    CinemaCard(modifier.semantics { contentDescription = description }, onClick, MaterialTheme.shapes.largeIncreased) {
        Box {
            Backdrop(session.poster, Modifier.matchParentSize())
            val veil = colors.surface
            Box(
                Modifier.matchParentSize()
                    .background(Brush.horizontalGradient(listOf(veil.copy(alpha = if (colors.isDark) 0.62f else 0.8f), veil.copy(alpha = if (colors.isDark) 0.9f else 0.95f))))
            )
            Row(Modifier.padding(14.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.travels(posterKey(LocalTab.current, LocalRoute.current, session.id))) {
                    Poster(
                        session.poster,
                        if (session.square) Modifier.size(100.dp) else Modifier.size(80.dp, 120.dp),
                        placeholder = if (session.square) R.drawable.ic_music_note else R.drawable.ic_movie,
                    )
                    Box(
                        Modifier.align(Alignment.BottomEnd)
                            .offset(6.dp, 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface)
                            .padding(2.dp)
                    ) {
                        ServerTile(session.serverType, size = 26.dp)
                    }
                }
                Column(Modifier.weight(1f).heightIn(min = maxOf(120.dp, room + 38.dp))) {
                    Text(session.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (name != null) Face(name, viewer?.photo)
                        Text(person, style = MaterialTheme.typography.bodyMediumEmphasized, color = colors.fgMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    session.device?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = colors.fgMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.weight(1f).heightIn(min = 8.dp))

                    val times = listOf("${format.clock(position)} / ${format.clock(session.durationMs)}", format.clock(position))
                    val digits = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TabularFigures)
                    if (largeText) {
                        PlaybackPill(session)
                        Spacer(Modifier.height(4.dp))
                        FirstFitting(times, digits, colors.fgMuted, Modifier.fillMaxWidth(), Alignment.CenterStart)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            PlaybackPill(session)
                            FirstFitting(times, digits, colors.fgMuted, Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    PlaybackProgress(position, session)
                }
            }
        }
    }
}

@Composable
internal fun rememberPosition(session: NowPlaying): Long {
    val time by
        produceState(SystemClock.elapsedRealtime(), session) {
            while (session.state == PlayState.Playing) {
                delay(1000)
                value = SystemClock.elapsedRealtime()
            }
        }
    return session.positionAt(time)
}

@Composable
private fun PlaybackPill(session: NowPlaying) {
    AnimatedContent(
        session.state to session.method,
        transitionSpec = { fadeIn(Motion.enter(200)) togetherWith fadeOut(Motion.exit(100)) },
        label = "playback",
    ) { (state, method) ->
        when {
            state == PlayState.Paused -> StatusPill(stringResource(R.string.now_playing_paused), Tone.Neutral, dot = false)
            state == PlayState.Buffering -> StatusPill(stringResource(R.string.now_playing_buffering), Tone.Neutral, dot = false)
            method == PlayMethod.Transcode -> StatusPill(stringResource(R.string.play_transcode), Tone.Warning, dot = false)
            method == PlayMethod.Remux -> StatusPill(stringResource(R.string.play_remux), Tone.Success, dot = false)
            method == PlayMethod.Direct -> StatusPill(stringResource(R.string.play_direct), Tone.Success, dot = false)
        }
    }
}

@Composable
internal fun PlaybackProgress(position: Long, session: NowPlaying) {
    val still = LocalReducedMotion.current
    val progress by
        animateFloatAsState(
            if (session.durationMs > 0) position.toFloat() / session.durationMs else 0f,
            tween(1000, easing = androidx.compose.animation.core.LinearEasing),
            label = "position",
        )
    val moving = session.state == PlayState.Playing && !still
    LinearWavyProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth().height(10.dp),
        color = WizarrTheme.colors.accent,
        trackColor = WizarrTheme.colors.surface4,
        amplitude = { if (moving) 0.8f else 0f },
        wavelength = 28.dp,
        waveSpeed = 14.dp,
    )
}

@Composable
fun NothingPlaying(words: String, modifier: Modifier = Modifier) {
    CinemaCard(modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphTile(R.drawable.ic_tv)
            Text(words, style = MaterialTheme.typography.bodyLarge, color = WizarrTheme.colors.fgMuted)
        }
    }
}
