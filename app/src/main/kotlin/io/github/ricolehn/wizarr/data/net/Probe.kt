package io.github.ricolehn.wizarr.data.net

import android.content.Context
import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

class Probe(private val client: OkHttpClient, private val context: Context) {
    sealed interface Outcome {
        data class Found(val base: HttpUrl) : Outcome

        data class NeedsLocalNetwork(val host: String) : Outcome

        data class Unencrypted(val base: HttpUrl) : Outcome

        data class NotSetUp(val base: HttpUrl) : Outcome

        data class NotWizarr(val base: HttpUrl) : Outcome

        data class Failed(val failure: ApiFailure) : Outcome

        data object BadAddress : Outcome
    }

    suspend fun find(input: String): Outcome {
        val candidates = ServerAddress.candidates(input)
        val host = candidates.firstOrNull()?.host ?: return Outcome.BadAddress
        val local = withContext(Dispatchers.IO) { LocalNetwork.resolvesLocal(host) }
        if (local && !LocalNetwork.granted(context) && !LocalNetwork.throughVpn(context)) return Outcome.NeedsLocalNetwork(host)

        val private = local || withContext(Dispatchers.IO) { isLoopback(host) }
        return when (val best = checkAll(candidates).minBy(::rank)) {
            is Outcome.Found -> if (best.base.isHttps || private) best else Outcome.Unencrypted(best.base)
            is Outcome.Failed -> if (best.failure is ApiFailure.LocalNetworkBlocked) Outcome.NeedsLocalNetwork(host) else best
            else -> best
        }
    }

    private suspend fun checkAll(candidates: List<HttpUrl>): List<Outcome> = coroutineScope {
        val answers = Channel<Pair<Int, Outcome>>(candidates.size)
        val checks = candidates.mapIndexed { index, url -> launch { answers.send(index to check(url)) } }
        val outcomes = sortedMapOf<Int, Outcome>()
        while (outcomes.size < candidates.size) {
            val found = outcomes.entries.firstOrNull { it.value is Outcome.Found }?.key
            if (found != null && (0 until found).all { it in outcomes }) break
            val (index, outcome) = (if (found == null) answers.receive() else withTimeoutOrNull(GRACE) { answers.receive() }) ?: break
            outcomes[index] = outcome
        }
        checks.forEach { it.cancel() }
        outcomes.values.toList()
    }

    private fun rank(outcome: Outcome): Int =
        when (outcome) {
            is Outcome.Found -> 0
            is Outcome.NotSetUp -> 1
            is Outcome.NotWizarr -> 3
            is Outcome.Failed ->
                if (outcome.failure is ApiFailure.LocalNetworkBlocked) 2
                else when ((outcome.failure as? ApiFailure.Offline)?.kind) {
                    ApiFailure.Offline.Kind.Certificate -> 2
                    ApiFailure.Offline.Kind.UnknownHost -> 4
                    ApiFailure.Offline.Kind.Timeout -> 5
                    else -> 6
                }
            else -> 7
        }

    private suspend fun check(base: HttpUrl): Outcome {
        val status =
            try {
                client.fetch(Request.Builder().url(base.resolve("api/status")!!).header("Accept", "application/json").build())
            } catch (failure: ApiFailure) {
                return Outcome.Failed(failure)
            }

        val final = ServerAddress.candidates(status.url.toString().substringBefore("api/status")).firstOrNull() ?: base
        if (status.code != 401 || text(status.body, "error") != "Unauthorized") return Outcome.NotWizarr(final)
        val health =
            try {
                client.fetch(Request.Builder().url(final.resolve("health")!!).build())
            } catch (failure: ApiFailure) {
                return Outcome.Failed(failure)
            }
        return when {
            "setup" in health.url.pathSegments -> Outcome.NotSetUp(final)
            text(health.body, "status") != null -> Outcome.Found(final)
            else -> Outcome.NotWizarr(final)
        }
    }

    private fun text(json: String, field: String): String? =
        runCatching { ((WizarrJson.parseToJsonElement(json) as? JsonObject)?.get(field) as? JsonPrimitive)?.contentOrNull }
            .getOrNull()

    private fun isLoopback(host: String) = runCatching { InetAddress.getByName(host).isLoopbackAddress }.getOrDefault(false)

    private companion object {
        const val GRACE = 1_200L
    }
}
