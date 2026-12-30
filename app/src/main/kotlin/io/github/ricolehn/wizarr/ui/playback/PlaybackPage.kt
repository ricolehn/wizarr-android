package io.github.ricolehn.wizarr.ui.playback

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.Episode
import io.github.ricolehn.wizarr.data.model.NowPlaying
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.model.PlayDetails
import io.github.ricolehn.wizarr.data.model.PlayMethod
import io.github.ricolehn.wizarr.data.model.PlayState
import io.github.ricolehn.wizarr.data.model.ServerType
import io.github.ricolehn.wizarr.data.model.WatchEvent
import io.github.ricolehn.wizarr.data.repo.Load
import io.github.ricolehn.wizarr.ui.app.LocalNavigator
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.LocalRoute
import io.github.ricolehn.wizarr.ui.app.LocalTab
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import io.github.ricolehn.wizarr.ui.app.and
import io.github.ricolehn.wizarr.ui.app.lowWindow
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.components.AmbientGlow
import io.github.ricolehn.wizarr.ui.components.Avatar
import io.github.ricolehn.wizarr.ui.components.Banner
import io.github.ricolehn.wizarr.ui.components.CinemaCard
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.GlyphTile
import io.github.ricolehn.wizarr.ui.components.Group
import io.github.ricolehn.wizarr.ui.components.GroupRow
import io.github.ricolehn.wizarr.ui.components.PersonAvatar
import io.github.ricolehn.wizarr.ui.components.Poster
import io.github.ricolehn.wizarr.ui.components.Rows
import io.github.ricolehn.wizarr.ui.components.SectionHeader
import io.github.ricolehn.wizarr.ui.components.ServerTile
import io.github.ricolehn.wizarr.ui.components.StatusPill
import io.github.ricolehn.wizarr.ui.components.Tone
import io.github.ricolehn.wizarr.ui.components.Words
import io.github.ricolehn.wizarr.ui.components.icon
import io.github.ricolehn.wizarr.ui.components.largeText
import io.github.ricolehn.wizarr.ui.components.rememberEntrance
import io.github.ricolehn.wizarr.ui.components.rememberPosterColor
import io.github.ricolehn.wizarr.ui.components.rise
import io.github.ricolehn.wizarr.ui.components.square
import io.github.ricolehn.wizarr.ui.components.travels
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.home.PlaybackProgress
import io.github.ricolehn.wizarr.ui.home.rememberPosition
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.people.rememberDirectory
import io.github.ricolehn.wizarr.ui.rememberNow
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.TabularFigures
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.text.NumberFormat
import java.time.Instant
import java.util.Locale

internal fun posterKey(tab: Tab, list: Route?, id: Any) = "poster:$tab:$list:$id"

@Composable
internal fun PlaybackPage(
    stream: NowPlaying?,
    event: WatchEvent?,
    id: Any,
    updates: Load<*>? = null,
    onRefresh: (suspend () -> Unit)? = null,
) {
    val repository = LocalRepository.current
    val people = rememberDirectory()
    val now by rememberNow(repository.clock)
    val title = stream?.title ?: event?.title.orEmpty()
    val episode = remember(title) { Episode.of(title) }
    val row = event?.takeIf { it.id == id }
    val poster = row?.poster ?: stream?.poster
    val details = stream?.details?.takeUnless { it == PlayDetails() } ?: event?.details ?: PlayDetails()
    val glow by rememberPosterColor(poster)
    val scroll = rememberScrollState()
    val hero = with(LocalDensity.current) { if (lowWindow) 100.dp.toPx() else 250.dp.toPx() }
    val collapsed by remember { derivedStateOf { scroll.value > hero } }
    val entrance = rememberEntrance()
    Page(
        title = if (collapsed) episode?.show ?: title else "",
        fold = rememberFold(scroll),
        background = { AmbientGlow(glow, scroll) },
        onRefresh = onRefresh,
    ) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(padding.and(bottom = 32.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val side = Modifier.widthIn(max = 640.dp).padding(horizontal = 16.dp)
            Hero(
                episode?.show ?: title,
                episode?.run { listOfNotNull("S$season E$number", name).joinToString(" · ") },
                poster,
                square = row?.kind?.square ?: (stream?.square == true),
                icon = row?.kind?.icon ?: if (stream?.square == true) R.drawable.ic_music_note else R.drawable.ic_movie,
                state = stream?.state ?: PlayState.Playing.takeIf { event?.active == true },
                side,
                Modifier.travels(rememberPosterKey(id)),
                Modifier.rise(entrance, 1),
            )
            if (updates?.failure != null) {
                Banner(
                    stringResource(R.string.failure_offline),
                    side.padding(top = 24.dp),
                    updates.at?.let { stringResource(R.string.stale, format.ago(it, now, inside = true)) },
                    R.drawable.ic_cloud_off,
                    Tone.Warning,
                )
            }
            if (stream != null && stream.durationMs > 0) Progress(stream, side.padding(top = 24.dp).rise(entrance, 1))
            Facts(
                event?.let(people::of) ?: people.named(stream?.person),
                stream,
                event,
                details,
                now,
                side.padding(top = if (stream != null) 12.dp else 24.dp).rise(entrance, 2),
            )
            Stream(stream?.method ?: event?.method, details, side.rise(entrance, 3))
        }
    }
}

@Composable
private fun rememberPosterKey(id: Any): String {
    val navigator = LocalNavigator.current
    val tab = LocalTab.current
    val here = LocalRoute.current
    return remember { navigator.stack(tab).let { stack -> posterKey(tab, stack.getOrNull(stack.lastIndexOf(here) - 1), id) } }
}

@Composable
private fun Hero(
    title: String,
    about: String?,
    poster: Picture?,
    square: Boolean,
    icon: Int,
    state: PlayState?,
    modifier: Modifier,
    travel: Modifier,
    details: Modifier,
) {
    val low = lowWindow
    val height = if (low) 144.dp else if (square) 180.dp else 210.dp
    val align = if (low) TextAlign.Start else TextAlign.Center
    val type = MaterialTheme.typography
    val cover: @Composable () -> Unit = {
        Poster(
            poster,
            travel.size(if (square) height else height * 2 / 3, height),
            shape = RoundedCornerShape(16.dp),
            placeholder = icon,
            iconSize = 48.dp,
        )
    }
    val words: @Composable () -> Unit = {
        Words(title, type.headlineMedium.copy(textAlign = align), Modifier.semantics { heading() })
        if (about != null) Words(about, type.bodyLarge.copy(textAlign = align), Modifier.padding(top = 2.dp), WizarrTheme.colors.fgMuted)
        if (state != null) StatePill(state, Modifier.padding(top = 12.dp))
    }
    if (low) {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            cover()
            Column(details.weight(1f)) { words() }
        }
    } else {
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            cover()
            Column(details.padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) { words() }
        }
    }
}

@Composable
private fun StatePill(state: PlayState, modifier: Modifier) {
    AnimatedContent(
        state,
        modifier,
        transitionSpec = { (fadeIn(Motion.enter(220, 60)) togetherWith fadeOut(Motion.exit(90))).using(SizeTransform(clip = false)) },
        contentAlignment = Alignment.Center,
        label = "state",
    ) {
        when (it) {
            PlayState.Playing -> StatusPill(stringResource(R.string.now_playing), Tone.Success)
            PlayState.Paused -> StatusPill(stringResource(R.string.now_playing_paused), Tone.Neutral, dot = false)
            PlayState.Buffering -> StatusPill(stringResource(R.string.now_playing_buffering), Tone.Neutral, dot = false)
            PlayState.Stopped -> StatusPill(stringResource(R.string.playback_ended), Tone.Neutral, dot = false)
        }
    }
}

@Composable
private fun Progress(stream: NowPlaying, modifier: Modifier) {
    val clock = LocalRepository.current.clock
    val position = rememberPosition(stream)
    val left = stream.durationMs - position / 1000 * 1000
    val format = format
    val colors = WizarrTheme.colors
    val figures = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = TabularFigures)
    val words = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TabularFigures)
    CinemaCard(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.Bottom) {
                Text(format.clock(position), style = figures)
                Text(format.clock(stream.durationMs), style = words, color = colors.fgMuted)
            }
            PlaybackProgress(position, stream)
            if (stream.state != PlayState.Stopped) {
                FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.playback_left, format.clock(left)), style = words, color = colors.fgMuted)
                    if (stream.state == PlayState.Playing) {
                        Text(stringResource(R.string.playback_ends, format.time(clock().plusMillis(left))), style = words, color = colors.fgMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun Facts(viewer: Person?, stream: NowPlaying?, event: WatchEvent?, details: PlayDetails, now: Instant, modifier: Modifier) {
    val navigator = LocalNavigator.current
    val servers by LocalRepository.current.servers.observe()
    val format = format
    val name = viewer?.name ?: stream?.person ?: event?.person?.ifBlank { null } ?: stringResource(R.string.now_playing_somebody)
    val app = listOfNotNull(details.app, event?.details?.version).joinToString(" ").ifEmpty { null }
    val device = details.device ?: app ?: stream?.device ?: event?.device
    val server = servers.value?.firstOrNull { if (event?.serverId != null) it.id == event.serverId else it.name == stream?.server }
    val serverName = server?.name ?: stream?.server ?: stream?.serverType?.takeUnless { it == ServerType.Other }?.label
    val type = server?.type ?: stream?.serverType ?: ServerType.Other
    val about = listOfNotNull(app, event?.details?.platform).filter { it != device }.distinct().joinToString(" · ")
    val started =
        fact(
            event?.startedAt?.let { "${format.day(it.atZone(format.zone).toLocalDate(), now)}, ${format.time(it)}" },
            R.string.playback_started,
            R.drawable.ic_calendar_month,
        )
    val running = stream != null || event?.active == true
    Rows(
        { index, count ->
            GroupRow(
                name,
                index,
                count,
                text = if (viewer != null) stringResource(R.string.playback_profile) else null,
                onClick = viewer?.let { { navigator.open(Route.Person(it.key)) } },
                leading = { if (viewer != null) PersonAvatar(viewer, now, size = 40.dp) else Avatar(name, size = 40.dp) },
                trailing = if (viewer != null) ({ Chevron() }) else null,
            )
        },
        started.takeUnless { running },
        fact(event?.watched?.takeUnless { running }?.let(format::duration), R.string.stat_watch_time, R.drawable.ic_schedule),
        device?.let { { index, count -> GroupRow(it, index, count, text = about.ifEmpty { null }, leading = { GlyphTile(R.drawable.ic_smart_display) }) } },
        serverName?.let {
            { index, count ->
                GroupRow(
                    it,
                    index,
                    count,
                    text = type.label.takeUnless { label -> label == it },
                    onClick = server?.let { { navigator.open(Route.Server(it.id)) } },
                    leading = { ServerTile(type) },
                    trailing = if (server != null) ({ Chevron() }) else null,
                )
            }
        },
        started.takeIf { running },
        fact(event?.details?.address?.replace(":", ":\u200B"), R.string.playback_address, R.drawable.ic_lan),
        modifier = modifier.animateContentSize(Motion.glide()),
    )
}

private fun fact(value: String?, @StringRes label: Int, @DrawableRes icon: Int): (@Composable (Int, Int) -> Unit)? =
    value?.let { { index, count -> GroupRow(it, index, count, text = stringResource(label), leading = { GlyphTile(icon) }) } }

@Composable private fun Chevron() = Glyph(R.drawable.ic_chevron_right, size = 20.dp, tint = WizarrTheme.colors.fgSubtle)

@Composable
private fun Stream(method: PlayMethod?, details: PlayDetails, modifier: Modifier) {
    val locale = format.locale
    val facts =
        listOf(
                R.string.playback_quality to details.quality?.let(::quality),
                R.string.playback_video to details.video?.let(::codec),
                R.string.playback_audio to details.audio?.let(::codec),
                R.string.playback_container to details.container?.let(::container),
                R.string.playback_speed to details.speed?.let { speed(it, locale) },
            )
            .filter { it.second != null }
    val count = facts.size + if (method != null) 1 else 0
    if (count == 0) return
    Column(modifier.padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.playback_stream))
        Group {
            if (method != null) {
                GroupRow(
                    stringResource(method.label),
                    0,
                    count,
                    text = stringResource(method.meaning),
                    leading = { GlyphTile(R.drawable.ic_play_arrow, tone = if (method == PlayMethod.Transcode) Tone.Warning else Tone.Success) },
                )
            }
            facts.forEachIndexed { index, (label, value) ->
                GroupRow(
                    stringResource(label),
                    index + count - facts.size,
                    count,
                    wide = true,
                    trailing = {
                        Text(
                            value.orEmpty(),
                            if (largeText) Modifier else Modifier.widthIn(max = 180.dp),
                            WizarrTheme.colors.fgMuted,
                            textAlign = if (largeText) TextAlign.Start else TextAlign.End,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                )
            }
        }
    }
}

private val PlayMethod.label: Int
    get() =
        when (this) {
            PlayMethod.Direct -> R.string.play_direct
            PlayMethod.Remux -> R.string.play_remux
            PlayMethod.Transcode -> R.string.play_transcode
        }

private val PlayMethod.meaning: Int
    get() =
        when (this) {
            PlayMethod.Direct -> R.string.playback_direct_text
            PlayMethod.Remux -> R.string.playback_remux_text
            PlayMethod.Transcode -> R.string.playback_transcode_text
        }

// Plex has only "1080" or "4k", the others write "1080p HEVC SDR".
internal fun quality(name: String): String = if (name.all(Char::isDigit)) "${name}p" else if (name.length < 4) name.uppercase() else name

internal fun speed(factor: String, locale: Locale): String =
    factor.removeSuffix("x").toBigDecimalOrNull()?.let { "${NumberFormat.getInstance(locale).format(it)}×" } ?: factor

internal fun codec(name: String): String =
    when (name.lowercase()) {
        "h264", "avc" -> "H.264"
        "h265" -> "HEVC"
        "mpeg2video" -> "MPEG-2"
        "mpeg4" -> "MPEG-4"
        "ac3" -> "AC-3"
        "eac3" -> "E-AC-3"
        "dca" -> "DTS"
        "truehd" -> "TrueHD"
        "opus" -> "Opus"
        "vorbis" -> "Vorbis"
        else -> if (' ' in name) name else name.uppercase()
    }

// Jellyfin lists every name of the format, such as "mov,mp4,m4a,3gp,3g2,mj2".
internal fun container(names: String): String {
    val all = names.lowercase().split(',').map { it.trim() }
    return when {
        "mp4" in all -> "MP4"
        "matroska" in all -> "MKV"
        "mpegts" in all -> "TS"
        else -> all.first().uppercase()
    }
}
