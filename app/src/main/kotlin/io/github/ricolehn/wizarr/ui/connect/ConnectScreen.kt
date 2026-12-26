package io.github.ricolehn.wizarr.ui.connect

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.net.LocalNetwork
import io.github.ricolehn.wizarr.data.net.ServerAddress
import io.github.ricolehn.wizarr.data.repo.ConnectionManager
import io.github.ricolehn.wizarr.data.store.Connection
import io.github.ricolehn.wizarr.ui.Links
import io.github.ricolehn.wizarr.ui.NetworkPermissionButton
import io.github.ricolehn.wizarr.ui.app.LocalGraph
import io.github.ricolehn.wizarr.ui.app.landing
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.ButtonSize
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.GreetingLogo
import io.github.ricolehn.wizarr.ui.components.LocalStageScope
import io.github.ricolehn.wizarr.ui.components.PasswordField
import io.github.ricolehn.wizarr.ui.components.Phase
import io.github.ricolehn.wizarr.ui.components.Tone
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.WizarrField
import io.github.ricolehn.wizarr.ui.components.WizarrSheet
import io.github.ricolehn.wizarr.ui.components.rememberEntrance
import io.github.ricolehn.wizarr.ui.components.rise
import io.github.ricolehn.wizarr.ui.components.shakes
import io.github.ricolehn.wizarr.ui.components.soft
import io.github.ricolehn.wizarr.ui.components.text
import io.github.ricolehn.wizarr.ui.components.travels
import io.github.ricolehn.wizarr.ui.openLink
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import okhttp3.HttpUrl

@Composable
fun ConnectScreen(model: ConnectModel) {
    val colors = WizarrTheme.colors
    val stage = LocalStageScope.current
    BackHandler(enabled = model.base != null && model.phase != Phase.Done) { model.changeServer() }
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.canvas)) {
        val side = maxWidth >= 720.dp && maxWidth > maxHeight
        PosterWall(
            model.posters,

            Modifier.fillMaxSize().leaves(stage, exit = scaleOut(Motion.move(620), 1.5f) + fadeOut(Motion.move(420, 60))),
            poster = if (maxWidth >= 600.dp) 148.dp else 118.dp,
        )
        var top by remember { mutableFloatStateOf(0f) }
        Box(
            Modifier.fillMaxSize().leaves(stage, exit = fadeOut(Motion.move(420))).drawBehind {
                fun veil(alpha: Float) = colors.canvas.copy(alpha = alpha)
                if (side) {
                    drawRect(Brush.horizontalGradient(0f to veil(0.25f), 0.42f to veil(0.7f), 0.66f to veil(1f)))
                } else {

                    val words = ((top + 104.dp.toPx()) / size.height).coerceIn(0.2f, 1f)
                    drawRect(
                        Brush.verticalGradient(
                            0f to veil(0.55f),
                            words * 0.3f to veil(0.18f),
                            words * 0.72f to veil(0.5f),
                            words to veil(0.94f),
                            (words + 0.05f).coerceAtMost(1f) to veil(1f),
                        )
                    )
                }
            }
        )
        Column(
            Modifier.align(if (side) Alignment.CenterEnd else Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime))
                .then(if (side) Modifier.fillMaxHeight().widthIn(max = 520.dp).padding(horizontal = 40.dp) else Modifier.widthIn(max = 560.dp).padding(horizontal = 24.dp))
                .onPlaced { top = it.positionInParent().y }
                .leaves(stage, exit = fadeOut(Motion.exit(160)) + slideOutVertically(Motion.exit(220)) { it / 10 })
                .verticalScroll(rememberScrollState())
                .padding(top = 24.dp, bottom = 12.dp),
            verticalArrangement = if (side) Arrangement.Center else Arrangement.Bottom,
        ) {
            Panel(model)
        }
    }
}

@Composable
private fun Modifier.leaves(stage: AnimatedVisibilityScope?, exit: ExitTransition): Modifier =
    if (stage == null) this
    else with(stage) { this@leaves.animateEnterExit(enter = fadeIn(Motion.enter(400)), exit = exit) }

@Composable
private fun Panel(model: ConnectModel) {
    val entrance = rememberEntrance()
    Refusals(model.refusals)
    GreetingLogo(68.dp, model.greetings, Modifier.travels(LOGO, LocalStageScope.current).landing())
    Spacer(Modifier.height(20.dp))
    AnimatedContent(
        model.base,
        transitionSpec = {
            val forward = if (targetState != null) 1 else -1
            (fadeIn(Motion.enter(260, 70)) + slideInHorizontally(Motion.move(360)) { forward * it / 6 } togetherWith
                    fadeOut(Motion.exit(110)) + slideOutHorizontally(Motion.move(300)) { -forward * it / 8 })
                .using(SizeTransform(clip = false) { _, _ -> Motion.move(360) })
        },
        label = "step",
    ) { base ->
        Column {
            if (base == null) AddressStep(model, Modifier.rise(entrance, 1)) else SignInStep(model, base)
        }
    }
}

@Composable
private fun Refusals(count: Int) {
    val haptics = LocalHapticFeedback.current
    var felt by remember { mutableIntStateOf(count) }
    LaunchedEffect(count) {
        if (count > felt) haptics.performHapticFeedback(HapticFeedbackType.Reject)
        felt = count
    }
}

@Composable
private fun Heading(title: String, text: String) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.displaySmall)
    Spacer(Modifier.height(10.dp))
    Text(text, style = MaterialTheme.typography.bodyLarge, color = WizarrTheme.colors.fgMuted)
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun AddressStep(model: ConnectModel, modifier: Modifier) {
    val focus = LocalFocusManager.current
    val context = LocalContext.current
    val find = {
        focus.clearFocus()
        model.find()
    }
    Column(modifier) {
        Heading(stringResource(R.string.connect_title), stringResource(R.string.connect_text))
        WizarrField(
            model.address,
            stringResource(R.string.connect_address),
            Modifier.shakes(model.refusals),
            placeholder = stringResource(R.string.connect_address_hint),
            icon = R.drawable.ic_public,
            enabled = model.phase == Phase.Idle,
            keyboard =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                ),
            onDone = { find() },
        )
        ObstacleCard(model)
        Spacer(Modifier.height(16.dp))
        WizarrButton(
            stringResource(R.string.connect_continue),
            { find() },
            Modifier.fillMaxWidth(),
            size = ButtonSize.Large,
            enabled = model.address.text.isNotBlank() || model.phase != Phase.Idle,
            phase = model.phase,
        )
        Spacer(Modifier.height(6.dp))
        WizarrButton(
            stringResource(R.string.connect_demo),
            model::openDemo,
            Modifier.fillMaxWidth(),
            kind = ButtonKind.Quiet,
            enabled = model.phase == Phase.Idle,
        )
        WizarrButton(
            stringResource(R.string.connect_privacy),
            { context.openLink(Links.PRIVACY) },
            Modifier.align(Alignment.CenterHorizontally),
            kind = ButtonKind.Faint,
            size = ButtonSize.Small,
        )
    }
}

@Composable
private fun SignInStep(model: ConnectModel, base: HttpUrl) {
    val withKey = model.method == ConnectModel.Method.Key
    Heading(
        stringResource(R.string.connect_welcome),
        stringResource(if (withKey) R.string.connect_key_text else R.string.connect_sign_in_text),
    )
    ServerChip(base, model::changeServer, model.phase == Phase.Idle)
    Spacer(Modifier.height(16.dp))
    SignInFields(model)
}

@Composable
fun SignInAgainSheet(onClose: () -> Unit) {
    val graph = LocalGraph.current

    val connection = remember(graph) { (graph.connections.state.value as? ConnectionManager.State.Ready)?.connection as? Connection.Server } ?: return
    val model = viewModel(key = "sign-in-again") { ConnectModel(graph, connection) }
    Refusals(model.refusals)
    WizarrSheet(onClose) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 16.dp)) {
            Heading(
                stringResource(R.string.sign_in),
                stringResource(if (model.method == ConnectModel.Method.Key) R.string.connect_key_text else R.string.connect_sign_in_text),
            )
            SignInFields(model)
        }
    }
}

@Composable
private fun SignInFields(model: ConnectModel) {
    val focus = LocalFocusManager.current
    val withKey = model.method == ConnectModel.Method.Key
    val signIn = {
        focus.clearFocus()
        model.signIn()
    }
    val idle = model.phase == Phase.Idle
    AnimatedContent(
        withKey,
        Modifier.shakes(model.refusals),
        transitionSpec = {
            (fadeIn(Motion.enter(220, 60)) togetherWith fadeOut(Motion.exit(90))).using(SizeTransform(clip = false) { _, _ -> Motion.move(280) })
        },
        label = "method",
    ) { key ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (key) {
                PasswordField(
                    model.apiKey,
                    stringResource(R.string.connect_api_key),
                    help = stringResource(R.string.connect_key_note),
                    icon = R.drawable.ic_key,
                    enabled = idle,
                    onDone = { signIn() },
                )
            } else {
                WizarrField(
                    model.username,
                    stringResource(R.string.connect_username),
                    Modifier.semantics { contentType = ContentType.Username },
                    icon = R.drawable.ic_person,
                    enabled = idle,
                    keyboard =
                        KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Next,
                        ),
                )
                PasswordField(
                    model.password,
                    stringResource(R.string.connect_password),
                    Modifier.semantics { contentType = ContentType.Password },
                    enabled = idle,
                    onDone = { signIn() },
                )
            }
        }
    }
    ObstacleCard(model)
    Spacer(Modifier.height(16.dp))
    val complete = if (withKey) model.apiKey.text.isNotBlank() else model.username.text.isNotBlank() && model.password.text.isNotEmpty()
    WizarrButton(
        stringResource(R.string.connect_sign_in),
        { signIn() },
        Modifier.fillMaxWidth(),
        size = ButtonSize.Large,
        enabled = complete || !idle,
        phase = model.phase,
    )
    Spacer(Modifier.height(6.dp))
    WizarrButton(
        stringResource(if (withKey) R.string.connect_use_password else R.string.connect_use_key),
        { model.use(if (withKey) ConnectModel.Method.Password else ConnectModel.Method.Key) },
        Modifier.fillMaxWidth(),
        kind = ButtonKind.Quiet,
        enabled = idle,
    )
}

@Composable
private fun ServerChip(base: HttpUrl, onClick: () -> Unit, enabled: Boolean) {
    val change = stringResource(R.string.connect_change)
    Surface(
        onClick,
        Modifier.heightIn(min = 48.dp).semantics { onClick(change, null) },
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        color = WizarrTheme.colors.surface3,
        contentColor = WizarrTheme.colors.fg,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Glyph(
                if (base.isHttps) R.drawable.ic_lock else R.drawable.ic_lan,
                size = 18.dp,
                tint = if (base.isHttps) WizarrTheme.colors.success else WizarrTheme.colors.fgMuted,
            )
            Text(
                ServerAddress.display(base),
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Glyph(R.drawable.ic_edit, size = 18.dp, tint = WizarrTheme.colors.fgSubtle)
        }
    }
}

@Composable
private fun ObstacleCard(model: ConnectModel) {

    var last by remember { mutableStateOf<Obstacle?>(null) }
    val now = model.obstacle
    LaunchedEffect(now) { if (now != null) last = now }
    AnimatedVisibility(
        now != null,
        enter = expandVertically(Motion.glide()) + fadeIn(Motion.enter(200, 60)),
        exit = shrinkVertically(Motion.move(220)) + fadeOut(Motion.exit(100)),
    ) {
        val obstacle = now ?: last ?: return@AnimatedVisibility
        val (title, text, icon) = obstacle.words(LocalResources.current)
        val tone = if (obstacle is Obstacle.LocalNetwork || obstacle is Obstacle.Unencrypted) Tone.Warning else Tone.Danger
        Surface(
            Modifier.fillMaxWidth().padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            shape = MaterialTheme.shapes.medium,
            color = tone.soft,
            contentColor = WizarrTheme.colors.fg,
        ) {
            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Glyph(icon, size = 22.dp, tint = tone.text)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = WizarrTheme.colors.fgMuted)
                    ObstacleAction(obstacle, model)
                }
            }
        }
    }
}

@Composable
private fun ObstacleAction(obstacle: Obstacle, model: ConnectModel) {
    if (obstacle !is Obstacle.Unencrypted && obstacle !is Obstacle.LocalNetwork) return
    Spacer(Modifier.height(8.dp))
    if (obstacle is Obstacle.LocalNetwork) {
        NetworkPermissionButton(obstacle.answer, onAnswer = model::localNetworkAnswered)
    } else {
        WizarrButton(stringResource(R.string.connect_unencrypted_action), model::continueUnencrypted, kind = ButtonKind.Secondary, size = ButtonSize.Small)
    }
}

const val LOGO = "logo"
