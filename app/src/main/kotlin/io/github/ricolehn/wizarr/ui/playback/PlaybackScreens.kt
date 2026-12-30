package io.github.ricolehn.wizarr.ui.playback

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.PlayState
import io.github.ricolehn.wizarr.data.model.WatchEvent
import io.github.ricolehn.wizarr.data.repo.Feed
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.ui.activity.ActivityModel
import io.github.ricolehn.wizarr.ui.app.AbsentPage
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.components.Bone
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.Notice
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.connect.SignInAgainSheet
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.time.Duration
import kotlinx.coroutines.launch

class PlayingModel(repository: WizarrRepository) : ViewModel() {
    val running = Feed(viewModelScope, repository.clock) { repository.history(2).orEmpty().filter { it.active } }
}

@Composable
fun PlayingScreen(id: String) {
    val repository = LocalRepository.current
    val model = viewModel { PlayingModel(repository) }
    var event by remember { mutableStateOf<WatchEvent?>(null) }
    val playing by repository.nowPlaying.observe(WizarrRepository.NOW_PLAYING_INTERVAL)
    val running by model.running.observe(if (event == null) WizarrRepository.LIST_INTERVAL else ActivityModel.INTERVAL)
    val live by repository.live.collectAsStateWithLifecycle()
    val found = playing.value?.firstOrNull { it.id == id }
    val play = found?.let { stream -> running.value?.firstOrNull { it.among(listOf(stream)) != null } }
    LaunchedEffect(found?.title) { if (play == null) model.running.refreshIfOlder(WizarrRepository.NOW_PLAYING_INTERVAL) }

    var last by remember { mutableStateOf(found) }
    if (found != null) {
        last = found
        if (play != null || event?.among(listOf(found)) == null) event = play
    }
    val stream = found ?: remember(last) { last?.run { copy(state = PlayState.Stopped, positionMs = positionAt(SystemClock.elapsedRealtime())) } }
    when {
        live != WizarrRepository.Live.On -> SignedOut(live)
        stream == null ->
            AbsentPage(
                playing,
                { repository.scope.launch { repository.nowPlaying.refresh() } },
                R.string.playback_gone,
                R.string.playback_gone_text,
                R.drawable.ic_smart_display,
            ) {
                PlaybackBones()
            }
        else -> PlaybackPage(stream, event, id, playing) { repository.nowPlaying.refresh() }
    }
}

class PlayModel(repository: WizarrRepository, first: WatchEvent) : ViewModel() {
    val event =
        Feed(viewModelScope, repository.clock, first) {
            val plays = repository.history(Duration.between(first.startedAt, repository.clock()).toDays().toInt() + 2)
            if (plays == null) first else plays.firstOrNull { it.id == first.id } ?: first.copy(active = false, watched = null)
        }
}

@Composable
fun PlayScreen(first: WatchEvent) {
    if (!first.active) {
        PlaybackPage(null, first, first.id)
        return
    }
    val repository = LocalRepository.current
    val model = viewModel { PlayModel(repository, first) }
    val load by model.event.observe()
    val playing by repository.nowPlaying.observe(WizarrRepository.NOW_PLAYING_INTERVAL)
    val live by repository.live.collectAsStateWithLifecycle()
    val event = load.value ?: first
    val stream = event.among(playing.value.orEmpty())
    LaunchedEffect(stream == null) { if (stream == null) model.event.refresh() }
    if (event.active && live != WizarrRepository.Live.On) {
        SignedOut(live)
    } else {
        PlaybackPage(stream, event, first.id, playing) {
            repository.nowPlaying.refresh()
            model.event.refresh()
        }
    }
}

@Composable
private fun SignedOut(live: WizarrRepository.Live) {
    var signIn by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    Page(title = "", fold = rememberFold(scroll)) { padding ->
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(padding), verticalArrangement = Arrangement.Center) {
            Notice(
                stringResource(R.string.live_off),
                text = stringResource(if (live == WizarrRepository.Live.Ended) R.string.live_ended_text else R.string.live_off_text),
                art = { Glyph(R.drawable.ic_smart_display, size = 48.dp, tint = WizarrTheme.colors.fgSubtle) },
            ) {
                WizarrButton(stringResource(R.string.sign_in), { signIn = true })
            }
        }
    }
    if (signIn) SignInAgainSheet { signIn = false }
}

@Composable
private fun ColumnScope.PlaybackBones() {
    Column(
        Modifier.align(Alignment.CenterHorizontally).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Bone(Modifier.size(140.dp, 210.dp), RoundedCornerShape(16.dp))
        Bone(Modifier.width(220.dp).height(28.dp))
        Bone(Modifier.width(96.dp).height(24.dp))
    }
    Bone(Modifier.fillMaxWidth().height(108.dp), MaterialTheme.shapes.large)
    Spacer(Modifier.height(12.dp))
    Bone(Modifier.fillMaxWidth().height(216.dp), MaterialTheme.shapes.large)
}
