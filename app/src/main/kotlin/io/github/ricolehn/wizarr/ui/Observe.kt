package io.github.ricolehn.wizarr.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ricolehn.wizarr.data.repo.Feed
import io.github.ricolehn.wizarr.data.repo.Load
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import java.time.Duration

@Composable
fun <T : Any> Feed<T>.observe(interval: Duration = WizarrRepository.LIST_INTERVAL): State<Load<T>> {
    val networks = LocalRepository.current.networks
    val flow = remember(this, interval, networks) { live(interval, networks) }
    return flow.collectAsStateWithLifecycle(remember(this) { state.value })
}
