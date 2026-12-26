package io.github.ricolehn.wizarr.ui.invites

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.Invite
import io.github.ricolehn.wizarr.data.model.InviteStatus
import io.github.ricolehn.wizarr.ui.Format
import io.github.ricolehn.wizarr.ui.components.QrCode
import io.github.ricolehn.wizarr.ui.components.RollingText
import io.github.ricolehn.wizarr.ui.components.WizarrLogo
import io.github.ricolehn.wizarr.ui.components.fitting
import io.github.ricolehn.wizarr.ui.components.rememberReturning
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.time.Instant
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Immutable
data class TicketText(
    val place: String,
    val guest: String?,
    val message: String?,
    val until: String,
    val access: String,
    val admits: String,

    val order: Triple<Int, Int, Int> = Triple(0, 0, 0),
)

fun Format.ticket(invite: Invite, place: String, now: Instant): TicketText =
    TicketText(
        place = place,
        guest = invite.guestName?.ifBlank { null },
        message = invite.guestMessage?.ifBlank { null },
        until = invite.expires?.let { shortDate(it, now) } ?: text(R.string.ticket_no_end),
        access = access(invite.accessDays),
        admits = admits(invite.admits),
    )

fun Format.access(days: Int?): String = days?.let(::days) ?: text(R.string.ticket_no_end)

fun Format.admits(people: Int?): String = people?.let(::number) ?: text(R.string.ticket_everyone)

@Stable
class TicketMotion(printed: Boolean) {
    private val rest = if (printed) 1f else 0f
    internal val feed = Animatable(rest)
    internal val ink = Animatable(rest)
    internal val shine = Animatable(0f)
    internal val tear = Animatable(0f)

    suspend fun print(haptics: HapticFeedback) = coroutineScope {
        launch {
            delay(180)
            ink.animateTo(1f, tween(580, easing = LinearEasing))
        }
        for (line in 1..LINES) {
            feed.animateTo(line / LINES.toFloat(), tween(72, easing = Motion.Emphasized))
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
        delay(140)
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        shine.snapTo(0f)
        shine.animateTo(1f, tween(760, easing = Motion.Emphasized))
    }

    suspend fun tear(haptics: HapticFeedback) {
        haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        tear.animateTo(1f, tween(620, easing = LinearEasing))
    }

    private companion object {
        const val LINES = 6
    }
}

private fun part(value: Float, from: Float, to: Float) = ((value - from) / (to - from)).coerceIn(0f, 1f)

@Composable
fun Ticket(
    text: TicketText,
    status: InviteStatus,
    code: String,
    url: String,
    modifier: Modifier = Modifier,
    motion: TicketMotion = remember { TicketMotion(printed = true) },
    upper: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().shine { motion.shine.value }) {
        TicketTop(
            text,
            upper.graphicsLayer {
                val torn = motion.tear.value
                translationY = -Motion.Decelerate.transform(torn) * 26.dp.toPx()
                rotationZ = -2.2f * Motion.Decelerate.transform(torn)
                alpha = 1f - part(torn, 0.62f, 1f)
            },
            status,
        )
        if (status == InviteStatus.Pending) {
            Box(Modifier.graphicsLayer { clip = motion.tear.value == 0f }) {
                TicketStub(
                    code,
                    url,
                    Modifier.graphicsLayer {
                        val torn = motion.tear.value
                        val open = Motion.Decelerate.transform(part(torn, 0f, 0.4f))
                        val fall = part(torn, 0.28f, 1f)
                        translationY = -(1f - motion.feed.value) * size.height + fall * fall * 760.dp.toPx()
                        transformOrigin = TransformOrigin(0.03f, 0f)
                        rotationZ = 6f * open + 13f * fall * fall
                        alpha = 1f - part(torn, 0.72f, 1f)
                    },
                ) {
                    motion.ink.value
                }
            }
        }
    }
}

@Composable
fun TicketTop(text: TicketText, modifier: Modifier = Modifier, status: InviteStatus = InviteStatus.Pending) {
    val colors = WizarrTheme.colors
    val open = status == InviteStatus.Pending
    val ink = if (open) colors.onAccentFill else colors.fg
    val paper =
        if (open) {

            val deep = if (ink.luminance() > 0.5f) Color.Black else Color.White
            listOf(lerp(colors.accentFill, deep, 0.06f), lerp(colors.accentFill, deep, 0.38f))
        } else {
            listOf(colors.surface3, colors.surface2)
        }
    CompositionLocalProvider(LocalContentColor provides ink) {
        Box(
            modifier.fillMaxWidth()
                .clip(TopShape)
                .background(Brush.verticalGradient(paper))
                .perforated(ink.copy(alpha = 0.42f))
        ) {
            WizarrLogo(
                204.dp,
                Modifier.align(Alignment.BottomEnd).offset(58.dp, 52.dp).graphicsLayer { rotationZ = -12f },
                background = Color.Transparent,
                tint = ink.copy(alpha = 0.075f),
            )
            Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 26.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    WizarrLogo(28.dp, background = ink.copy(alpha = 0.16f), tint = ink)
                    Text(text.place, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(22.dp))
                Words(text)
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Field(stringResource(R.string.ticket_until), text.until, text.order.first, Modifier.weight(1.3f))
                    Field(stringResource(R.string.ticket_access), text.access, text.order.second, Modifier.weight(1.1f))
                    Field(stringResource(R.string.ticket_admits), text.admits, text.order.third, Modifier.weight(0.75f))
                }
            }
            if (!open) {
                Stamp(
                    stringResource(if (status == InviteStatus.Used) R.string.ticket_used else R.string.ticket_expired),
                    Modifier.align(Alignment.TopEnd).padding(top = 40.dp, end = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun Words(text: TicketText) {
    val muted = LocalContentColor.current.copy(alpha = 0.88f)
    Column(Modifier.animateContentSize(Motion.glide())) {
        if (text.guest != null) {
            Text(stringResource(R.string.ticket_for), style = MaterialTheme.typography.labelMedium, color = muted)
        }
        Text(
            text.guest ?: stringResource(R.string.ticket_invited),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.displaySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        AnimatedVisibility(
            text.message != null,
            enter = expandVertically(Motion.glide()) + fadeIn(Motion.enter(200, 60)),
            exit = shrinkVertically(Motion.move(220)) + fadeOut(Motion.exit(90)),
        ) {
            Text(
                text.message.orEmpty(),
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = muted,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Field(label: String, value: String, order: Int, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val room = maxWidth
        Column {
            Text(
                label,
                style = fitting(label, MaterialTheme.typography.labelSmall, room),
                color = LocalContentColor.current.copy(alpha = 0.88f),
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            RollingText(value, order, style = fitting(value, MaterialTheme.typography.titleMedium, room, apart = true))
        }
    }
}

@Composable
private fun Stamp(text: String, modifier: Modifier) {
    val dry = rememberReturning()
    val press = remember { Animatable(if (dry) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (dry) return@LaunchedEffect
        delay(260)
        press.animateTo(1f, Motion.pop())
    }
    val ink = WizarrTheme.colors.fgSubtle
    Text(
        text.uppercase(),
        modifier
            .graphicsLayer {
                val scale = 1.7f - 0.7f * press.value
                scaleX = scale
                scaleY = scale
                rotationZ = -11f
                alpha = press.value.coerceIn(0f, 1f)
            }
            .border(2.5.dp, ink, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        style = MaterialTheme.typography.titleMediumEmphasized.copy(letterSpacing = 0.12.em),
        color = ink,
    )
}

@Composable
private fun TicketStub(code: String, url: String, modifier: Modifier = Modifier, ink: () -> Float) {
    val description = stringResource(R.string.ticket_qr)
    Column(
        modifier.fillMaxWidth()
            .clip(StubShape)
            .background(Paper)
            .then(if (WizarrTheme.colors.isDark) Modifier else Modifier.border(1.dp, WizarrTheme.colors.line, StubShape))
            .padding(top = 28.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        QrCode(url, Modifier.size(196.dp).semantics { contentDescription = description }, PaperInk, ink)
        Spacer(Modifier.height(16.dp))
        BoxWithConstraints(Modifier.padding(horizontal = 24.dp)) {
            Text(
                code,
                Modifier.heightIn(min = 28.dp).graphicsLayer { alpha = part(ink(), 0.7f, 1f) },
                style = fitting(code, MaterialTheme.typography.titleLarge.copy(letterSpacing = 0.18.em), maxWidth),
                color = PaperInk,
                maxLines = 1,
            )
        }
    }
}

private val Paper = Color(0xFFFBFBFC)
private val PaperInk = Color(0xFF10131A)
