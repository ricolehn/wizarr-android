package io.github.ricolehn.wizarr.data

import java.util.concurrent.CopyOnWriteArrayList
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.HttpUrl

fun upstream(name: String): String =
    checkNotNull(FakeWizarr::class.java.getResourceAsStream("/upstream/$name")) { name }.bufferedReader().use { it.readText() }

class FakeWizarr : Dispatcher(), AutoCloseable {
    private val server = MockWebServer().also { it.dispatcher = this }
    val requests = CopyOnWriteArrayList<RecordedRequest>()

    val answers = HashMap<String, () -> MockResponse>()
    var keyWorks = true

    val base: HttpUrl
        get() = server.url("/")

    fun start() = apply { server.start() }

    override fun close() = server.close()

    fun paths(): List<String> = requests.map { "${it.method} ${it.url.encodedPath}" }

    override fun dispatch(request: RecordedRequest): MockResponse {
        requests += request
        val path = request.url.encodedPath
        answers["${request.method} $path"]?.let { return it() }
        return if (path.startsWith("/api/")) rest(request, path.removePrefix("/api/")) else web(request, path)
    }

    private fun rest(request: RecordedRequest, path: String): MockResponse {
        val key = request.headers["X-API-Key"]
        if (key != OTHER_KEY && (key != KEY || !keyWorks)) {
            return if (request.method == "GET") json("api-refused.json", 401) else json("api-write-refused.json", 400)
        }
        val file = "api-${path.replace('/', '-')}.json"
        return if (request.method == "GET" && javaClass.getResource("/upstream/$file") != null) json(file)
        else MockResponse.Builder().code(404).body("""{"error": "Not found"}""").build()
    }

    private fun web(request: RecordedRequest, path: String): MockResponse {
        val body = request.body?.utf8().orEmpty()
        val signedIn = request.headers["Cookie"].orEmpty().contains("session=signed-in")
        return when {
            path == "/login" && request.method == "GET" -> page("login.html").setHeader("Set-Cookie", "session=new; Path=/; HttpOnly").build()
            path == "/login" && "password=$PASSWORD" in body && "csrf_token=token-for-tests" in body ->
                moved("/admin").setHeader("Set-Cookie", "session=signed-in; Path=/; HttpOnly").build()
            path == "/login" -> page("login-wrong.html").build()
            !signedIn -> moved("/login").build()
            path == "/admin" -> page("admin.html").build()
            path == "/logout" -> moved("/login").setHeader("Set-Cookie", "session=; Path=/; Max-Age=0").build()
            request.method == "POST" && request.headers["X-CSRFToken"] != "token-for-tests" ->
                MockResponse.Builder().code(400).setHeader("X-Wizarr-Request-Error", "csrf").build()
            path == "/settings/api-keys/create" -> page("key-created.html").build()
            path.startsWith("/settings/api-keys/") -> page("key-taken.html").build()
            path == "/now-playing-cards" -> page("now-playing.html").build()
            path == "/users/table" -> page("users-table.html").build()
            path == "/user/1" -> page("user.html").build()
            path == "/user/1/libraries" -> json("user-libraries.json")
            path == "/settings/servers/health/all" -> json("health.json")
            path == "/activity/export" -> json("history.json")
            else -> MockResponse.Builder().code(404).build()
        }
    }

    private fun page(name: String) = MockResponse.Builder().setHeader("Content-Type", "text/html").body(upstream(name))

    private fun moved(to: String) = MockResponse.Builder().code(302).setHeader("Location", to)

    private fun json(name: String, code: Int = 200) =
        MockResponse.Builder().code(code).setHeader("Content-Type", "application/json").body(upstream(name)).build()

    companion object {

        const val KEY = "key-for-tests"

        const val OTHER_KEY = "key-of-my-own"
        const val PASSWORD = "right"
    }
}
