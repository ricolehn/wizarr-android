package io.github.ricolehn.wizarr.data.net

import io.github.ricolehn.wizarr.BuildConfig
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

val WizarrJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
}

// Keep the base client cookie-free; Wizarr treats API calls with a session cookie as web form requests.
fun baseHttpClient(vararg guards: Interceptor): OkHttpClient =
    OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder().header("User-Agent", "WizarrAndroid/${BuildConfig.VERSION_NAME}").build()
            )
        }
        .apply { guards.forEach(::addInterceptor) }
        .build()

// Strip auth headers on cross-host redirects or HTTPS->HTTP downgrades.
fun OkHttpClient.Builder.keepSecretsFor(base: HttpUrl): OkHttpClient.Builder = addNetworkInterceptor { chain ->
    val request = chain.request()
    when {
        request.url.host == base.host && (request.isHttps || !base.isHttps) -> chain.proceed(request)
        request.body != null -> throw ApiFailure.Unexpected("Redirected to another page")
        else -> chain.proceed(request.newBuilder().removeHeader(API_KEY_HEADER).removeHeader("Cookie").build())
    }
}

const val API_KEY_HEADER = "X-API-Key"

class HttpResult(val code: Int, val body: String, val headers: Headers, val url: HttpUrl) {
    val ok: Boolean
        get() = code in 200..299

    val retryAfter
        get() = headers["Retry-After"]?.toLongOrNull()?.seconds
}

suspend fun OkHttpClient.fetch(request: Request): HttpResult =
    try {
        val response = newCall(request).await()
        withContext(Dispatchers.IO) {
            response.use { HttpResult(it.code, it.body.string(), it.headers, it.request.url) }
        }
    } catch (error: IOException) {
        throw ApiFailure.from(error)
    }

internal suspend fun <T> reading(block: () -> T): T = withContext(Dispatchers.Default) { block() }

internal suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(
        object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!continuation.isCancelled) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                continuation.resume(response) { _, value, _ -> value.close() }
            }
        }
    )
}
