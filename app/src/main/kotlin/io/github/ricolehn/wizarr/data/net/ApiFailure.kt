package io.github.ricolehn.wizarr.data.net

import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlin.time.Duration

sealed class ApiFailure(message: String, cause: Throwable? = null) : IOException(message, cause) {

    val lost: Boolean
        get() =
            when (this) {
                is Offline -> kind != Offline.Kind.Certificate && kind != Offline.Kind.Timeout

                is Refused -> code in 502..504
                else -> false
            }

    class Unauthorized(message: String = "Unauthorized") : ApiFailure(message)

    class SessionEnded : ApiFailure("Session ended")

    class NotFound(message: String) : ApiFailure(message)

    class RateLimited(val retryAfter: Duration?) : ApiFailure("Too many requests")

    class Refused(val code: Int, val reason: String?) : ApiFailure(reason ?: "HTTP $code")

    class Unexpected(message: String, cause: Throwable? = null) : ApiFailure(message, cause)

    class Offline(val kind: Kind, cause: Throwable) : ApiFailure(cause.message ?: kind.name, cause) {
        enum class Kind { UnknownHost, Unreachable, Timeout, Certificate, Interrupted }
    }

    class LocalNetworkBlocked : ApiFailure("Local network permission missing")

    companion object {
        fun from(error: Throwable): ApiFailure =
            when (error) {
                is ApiFailure -> error
                is UnknownHostException -> Offline(Offline.Kind.UnknownHost, error)
                is SSLException -> Offline(Offline.Kind.Certificate, error)
                is ConnectException, is NoRouteToHostException -> Offline(Offline.Kind.Unreachable, error)
                is InterruptedIOException -> Offline(Offline.Kind.Timeout, error)
                is IOException -> Offline(Offline.Kind.Interrupted, error)
                else -> Unexpected(error.message ?: error.javaClass.simpleName, error)
            }
    }
}
