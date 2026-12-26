package io.github.ricolehn.wizarr.ui.connect

import android.content.res.Resources
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import io.github.ricolehn.wizarr.AppGraph
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.demo.DemoBackend
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.PosterWall
import io.github.ricolehn.wizarr.data.net.Probe
import io.github.ricolehn.wizarr.data.net.ServerAddress
import io.github.ricolehn.wizarr.data.repo.ConnectionManager
import io.github.ricolehn.wizarr.data.store.Connection
import io.github.ricolehn.wizarr.ui.NetworkAnswer
import io.github.ricolehn.wizarr.ui.components.Phase
import io.github.ricolehn.wizarr.ui.explain
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

sealed interface Obstacle {

    data class Told(val title: Int, val text: Int, val about: String? = null, val icon: Int = R.drawable.ic_error) : Obstacle

    data class Failed(val failure: ApiFailure, val host: String) : Obstacle

    data class LocalNetwork(val host: String, val answer: NetworkAnswer = NetworkAnswer.Open) : Obstacle

    data class Unencrypted(val base: HttpUrl) : Obstacle
}

class ConnectModel(private val graph: AppGraph, again: Connection.Server? = null) : ViewModel() {
    enum class Method { Password, Key }

    val address = TextFieldState()
    val username = TextFieldState(again?.username.orEmpty())
    val password = TextFieldState()
    val apiKey = TextFieldState()

    var base by mutableStateOf(again?.url?.toHttpUrlOrNull())
        private set

    var method by mutableStateOf(Method.Password)
        private set

    var phase by mutableStateOf(Phase.Idle)
        private set

    var obstacle by mutableStateOf<Obstacle?>(null)
        private set

    var refusals by mutableIntStateOf(0)
        private set

    var greetings by mutableIntStateOf(0)
        private set

    var posters by mutableStateOf(DemoBackend.posters)
        private set

    private var network = NetworkAnswer.Open
    private var job: Job? = null
    private var opening = false

    fun find() = work {
        val outcome = graph.probe.find(address.text.toString())
        when (outcome) {
            is Probe.Outcome.Found -> found(outcome.base)
            is Probe.Outcome.Unencrypted -> obstacle = Obstacle.Unencrypted(outcome.base)
            is Probe.Outcome.NeedsLocalNetwork -> {
                obstacle = Obstacle.LocalNetwork(outcome.host, network)
                if (network != NetworkAnswer.Open) refusals++
            }
            is Probe.Outcome.NotSetUp ->
                refuse(Obstacle.Told(R.string.connect_not_set_up, R.string.connect_not_set_up_text, ServerAddress.display(outcome.base), R.drawable.ic_info))
            is Probe.Outcome.NotWizarr ->
                refuse(Obstacle.Told(R.string.connect_not_wizarr, R.string.connect_not_wizarr_text, ServerAddress.display(outcome.base), R.drawable.ic_search))
            is Probe.Outcome.Failed -> refuse(Obstacle.Failed(outcome.failure, host()))
            Probe.Outcome.BadAddress -> refuse(Obstacle.Told(R.string.connect_bad_address, R.string.connect_bad_address_text))
        }
    }

    fun localNetworkAnswered(answer: NetworkAnswer?) {
        val waiting = obstacle as? Obstacle.LocalNetwork ?: return
        if (answer == null) return find()
        network = answer
        obstacle = waiting.copy(answer = answer)
    }

    fun continueUnencrypted() {
        val base = (obstacle as? Obstacle.Unencrypted)?.base ?: return
        obstacle = null
        found(base)
    }

    fun changeServer() {
        job?.cancel()
        phase = Phase.Idle
        base = null
        obstacle = null
        password.clearText()
        apiKey.clearText()
    }

    fun use(method: Method) {
        this.method = method
        obstacle = null
    }

    fun signIn() {
        val base = base ?: return
        work(keepWorking = true) {
            val result =
                if (method == Method.Password) {
                    graph.connections.signInWithPassword(base, username.text.toString().trim(), password.text.toString())
                } else {
                    graph.connections.signInWithKey(base, apiKey.text.toString())
                }
            when (result) {
                ConnectionManager.Result.Done -> succeed()
                ConnectionManager.Result.WrongPassword ->
                    refuse(Obstacle.Told(R.string.connect_wrong_password, R.string.connect_wrong_password_text, icon = R.drawable.ic_lock))
                ConnectionManager.Result.WrongKey ->
                    refuse(Obstacle.Told(R.string.connect_wrong_key, R.string.connect_wrong_key_text, icon = R.drawable.ic_key))
                ConnectionManager.Result.NeedsPasskey -> {
                    method = Method.Key
                    refuse(Obstacle.Told(R.string.connect_passkey, R.string.connect_passkey_text, icon = R.drawable.ic_fingerprint))
                }
                ConnectionManager.Result.NoPasswordSignIn -> {
                    method = Method.Key
                    refuse(Obstacle.Told(R.string.connect_no_password, R.string.connect_no_password_text, icon = R.drawable.ic_vpn_lock))
                }
                ConnectionManager.Result.NotSetUp ->
                    refuse(Obstacle.Told(R.string.connect_not_set_up, R.string.connect_not_set_up_text, ServerAddress.display(base), R.drawable.ic_info))
                is ConnectionManager.Result.Failed -> refuse(Obstacle.Failed(result.failure, ServerAddress.display(base)))
            }
        }
    }

    fun openDemo() {

        if (opening || phase != Phase.Idle) return
        opening = true
        obstacle = null
        viewModelScope.launch {
            greetings++
            val result = graph.connections.openDemo()
            if (result is ConnectionManager.Result.Failed) refuse(Obstacle.Failed(result.failure, host()))
            opening = false
        }
    }

    private fun host() = address.text.toString().trim().substringAfter("://").substringBefore('/')

    private fun succeed() {
        phase = Phase.Done
        password.clearText()
        apiKey.clearText()
    }

    private fun refuse(obstacle: Obstacle) {
        this.obstacle = obstacle
        refusals++
    }

    private fun found(base: HttpUrl) {
        this.base = base
        method = Method.Password
        greetings++
        viewModelScope.launch { hangPosters(base) }
    }

    private suspend fun hangPosters(base: HttpUrl) {
        val own =
            try {
                PosterWall.load(graph.http, base).take(WALL_SIZE)
            } catch (_: ApiFailure) {
                return
            }
        val context = graph.context
        val loader = SingletonImageLoader.get(context)
        val loaded = mutableListOf<String>()
        withTimeoutOrNull(4_000) {
            own.map { url ->
                    async {
                        if (loader.execute(ImageRequest.Builder(context).data(url).build()) is SuccessResult) loaded += url
                    }
                }
                .awaitAll()
        }
        if (loaded.size >= ENOUGH && this.base == base) posters = loaded.toList()
    }

    private fun work(keepWorking: Boolean = false, block: suspend () -> Unit) {
        if (phase != Phase.Idle) return
        phase = Phase.Working
        obstacle = null
        job = viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {

                throw cancelled
            } catch (error: Exception) {

                refuse(Obstacle.Failed(ApiFailure.from(error), host()))
            }
            if (!(keepWorking && phase == Phase.Done)) phase = Phase.Idle
        }
    }

    companion object {
        const val WALL_SIZE = 16
        const val ENOUGH = 4
    }
}

fun Obstacle.words(resources: Resources): Triple<String, String, Int> =
    when (this) {
        is Obstacle.Told -> Triple(resources.getString(title), resources.getString(text, about.orEmpty()), icon)
        is Obstacle.Failed -> failure.explain(resources, host).let { Triple(it.title, it.text, it.icon) }
        is Obstacle.LocalNetwork ->
            Triple(
                resources.getString(R.string.connect_local),
                resources.getString(
                    when (answer) {
                        NetworkAnswer.Open -> R.string.connect_local_text
                        NetworkAnswer.No -> R.string.connect_local_denied_text
                        NetworkAnswer.Final -> R.string.connect_local_final_text
                    },
                    host,
                ),
                R.drawable.ic_router,
            )
        is Obstacle.Unencrypted ->
            Triple(
                resources.getString(R.string.connect_unencrypted),
                resources.getString(R.string.connect_unencrypted_text, ServerAddress.display(base)),
                R.drawable.ic_lock_open,
            )
    }
