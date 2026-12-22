package io.github.ricolehn.wizarr.data.repo

import io.github.ricolehn.wizarr.data.net.ApiFailure
import java.time.Duration
import java.time.Instant
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class Load<out T>(
    val value: T? = null,
    val loading: Boolean = false,
    val failure: ApiFailure? = null,
    val at: Instant? = null,
) {
    val pending: Boolean
        get() = value == null && failure == null

    inline fun <R> map(transform: (T) -> R): Load<R> = Load(value?.let(transform), loading, failure, at)
}

class Feed<T : Any>(
    private val scope: CoroutineScope,
    private val clock: () -> Instant = Instant::now,
    initial: T? = null,
    private val onFresh: (T) -> Unit = {},
    private val fetch: suspend () -> T,
) {
    private val current = MutableStateFlow(Load(initial))
    val state: StateFlow<Load<T>> = current.asStateFlow()

    private val lock = Any()
    private var inFlight: CompletableDeferred<ApiFailure?>? = null
    private var editVersion = 0

    suspend fun refresh(): ApiFailure? {
        val (job, isOwner) =
            synchronized(lock) {
                inFlight?.let { it to false }
                    ?: CompletableDeferred<ApiFailure?>().also { inFlight = it }.let { it to true }
            }
        if (isOwner) scope.launch { job.complete(load()) }.invokeOnCompletion { job.cancel() }
        return job.await()
    }

    suspend fun refreshIfOlder(age: Duration): ApiFailure? {
        val load = current.value
        val fresh = load.failure == null && load.at != null && Duration.between(load.at, clock()) < age
        return if (fresh) null else refresh()
    }

    fun edit(change: (T) -> T) {
        synchronized(lock) { editVersion++ }
        current.update { load -> load.copy(value = load.value?.let(change)) }
        current.value.value?.let(onFresh)
    }

    fun live(interval: Duration, networks: StateFlow<Int> = MutableStateFlow(0)): Flow<Load<T>> = channelFlow {
        launch {
            var failures = 0
            var lastNetwork = networks.value
            refreshIfOlder(interval)
            while (true) {
                val failure = current.value.failure
                if (failure == null) {
                    failures = 0
                    delay(interval.toMillis())
                } else {
                    val waitMs = retryDelayMs(failure, failures++, interval.toMillis() * 3)
                    withTimeoutOrNull(waitMs) { networks.first { it != lastNetwork } }
                }
                lastNetwork = networks.value
                refresh()
            }
        }
        state.collect { send(it) }
    }

    private fun retryDelayMs(failure: ApiFailure, failures: Int, maxMs: Long): Long {
        if (!failure.lost) return maxMs
        return min(maxMs, RETRY_MIN_MS shl min(failures, 10))
    }

    private suspend fun load(): ApiFailure? {
        current.update { it.copy(loading = true) }
        var failure: ApiFailure? = null
        try {
            val versionBefore = synchronized(lock) { editVersion }
            val value = fetch()
            if (versionBefore == synchronized(lock) { editVersion }) {
                current.value = Load(value, loading = false, failure = null, at = clock())
                onFresh(value)
            } else {
                current.update { it.copy(loading = false, failure = null) }
            }
        } catch (cancelled: CancellationException) {
            current.update { it.copy(loading = false) }
            throw cancelled
        } catch (error: Exception) {
            failure = ApiFailure.from(error)
            current.update { it.copy(loading = false, failure = failure) }
        } finally {
            synchronized(lock) { inFlight = null }
        }
        return failure
    }

    private companion object {
        const val RETRY_MIN_MS = 5_000L
    }
}
