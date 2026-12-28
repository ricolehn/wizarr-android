package io.github.ricolehn.wizarr.watch

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.ricolehn.wizarr.AppGraph
import io.github.ricolehn.wizarr.data.FakeWizarr
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.repo.ConnectionManager
import io.github.ricolehn.wizarr.data.store.SecretBox
import io.github.ricolehn.wizarr.ui.eagerImages
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class WatchTest {
    private object Open : SecretBox {
        override fun seal(plain: String) = plain

        override fun open(sealed: String) = sealed

        override fun forget() = Unit
    }

    private class Guest(val id: Int, val name: String, val server: String = "Cabin", var end: Instant? = null)

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val wizarr = FakeWizarr().start()
    private val graph = AppGraph(app, Open)
    private val soon = Instant.now().plus(Duration.ofHours(50)).truncatedTo(ChronoUnit.SECONDS)
    private val guests = mutableListOf(Guest(1, "lena"), Guest(2, "kai", end = soon))

    private val notices
        get() =
            shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.map {
                it.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
            }

    private val jobs
        get() = WorkManager.getInstance(app).getWorkInfosByTag(ExtendWorker::class.java.name).get()

    private val changes
        get() = wizarr.paths().filter { it.startsWith("PUT") }

    private val repository
        get() = (graph.connections.state.value as ConnectionManager.State.Ready).repository

    private fun run(block: suspend () -> Unit) = runBlocking { withTimeout(20.seconds) { block() } }

    @Before
    fun signIn() = run {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        wizarr.answers["GET /api/users"] = {
            val users =
                guests.joinToString(",") {
                    """{"id": ${it.id}, "username": "${it.name}", "email": "${it.name}@example.com", "server": "${it.server}",
                        "server_type": "emby", "expires": ${it.end?.let { end -> "\"$end\"" }}}"""
                }
            MockResponse.Builder().body("""{"users": [$users]}""").build()
        }

        wizarr.answers["GET /users/table"] = { MockResponse.Builder().body("""<div id="user_table"></div>""").build() }
        repeat(9) { id ->
            wizarr.answers["PUT /api/users/$id/update-expiry"] = {
                val body = wizarr.requests.last().body!!.utf8()
                val end = Regex(""""expires":"([^"]+)"""").find(body)!!.groupValues[1]
                guests.first { it.id == id }.end = Instant.parse(end)
                MockResponse.Builder().body("""{"message": "ok", "new_expiry": "$end"}""").build()
            }
        }
        assertEquals(
            ConnectionManager.Result.Done,
            graph.connections.signInWithPassword(wizarr.base, "alex", FakeWizarr.PASSWORD),
        )
        graph.settings.setNotifyJoined(true)
        graph.settings.setNotifyExpiring(true)
        graph.watch.notices.createChannels()
    }

    @After
    fun stop() {
        graph.scope.cancel()
        wizarr.close()
    }

    private fun extension(end: Instant) = Extension(2, end, 30)

    @Test
    fun reportsWhatIsNewOnce() = run {
        graph.watch.look(inFront = false)
        assertEquals(listOf("Access of kai ends in 2 days"), notices)
        guests += Guest(3, "robin")
        graph.watch.look(inFront = false)
        assertEquals(setOf("Access of kai ends in 2 days", "robin joined"), notices.toSet())
        graph.watch.notices.clear()
        graph.watch.look(inFront = false)
        assertEquals(emptyList<String>(), notices)
    }

    private val faces
        get() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.associate { note ->
            val title = note.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
            guests.single { it.name in title }.name to (note.getLargeIcon() != null)
        }

    @Test
    fun showsWhomItIsAbout() = run {
        eagerImages(network = true)
        wizarr.answers["GET /users/table"] = {
            val rows = guests.joinToString("") { """<div data-user-id="${it.id}"><img src="/photo/${it.name}"><a data-person-name>${it.name}</a><span class="badge"><span class="dot"></span></span></div>""" }
            MockResponse.Builder().body(rows).build()
        }
        wizarr.answers["GET /photo/kai"] = {
            MockResponse.Builder().setHeader("Content-Type", "image/webp").body(Buffer().write(File("src/main/assets/demo/people/kai.webp").readBytes())).build()
        }
        graph.watch.look(inFront = false)
        assertEquals(mapOf("kai" to true), faces)

        assertEquals(null, wizarr.requests.last { it.url.encodedPath == "/photo/kai" }.headers["Cookie"])
        graph.watch.extend(extension(soon))
        assertEquals("it stays when the days are added", mapOf("kai" to true), faces)
        guests += Guest(3, "robin")
        graph.watch.look(inFront = false)
        assertEquals("nobody has a photo of robin", false, faces["robin"])
    }

    @Test
    fun staysQuietInFrontOfTheEyes() = run {
        graph.watch.look(inFront = true)
        guests += Guest(3, "robin")
        graph.watch.look(inFront = true)
        graph.watch.look(inFront = false)
        assertEquals(emptyList<String>(), notices)
    }

    @Test
    fun theButtonAddsTheDaysOnce() = run {
        guests += Guest(4, "kai", "Northlight Cinema", soon.plus(4, ChronoUnit.DAYS))
        graph.watch.look(inFront = false)
        graph.watch.extend(extension(soon))
        val until = soon.plus(30, ChronoUnit.DAYS)
        assertEquals(listOf(until, until), guests.filter { it.name == "kai" }.map { it.end })
        assertEquals(listOf("kai"), notices)
        graph.watch.extend(extension(soon))
        assertEquals(listOf(until, until), guests.filter { it.name == "kai" }.map { it.end })
        assertEquals(2, changes.size)
    }

    @Test
    fun saysWhenItDidNotWork() = run {
        graph.watch.look(inFront = false)
        wizarr.answers["PUT /api/users/2/update-expiry"] = { MockResponse.Builder().code(500).body("""{"error": "No"}""").build() }
        graph.watch.extend(extension(soon))
        assertEquals(listOf("Access was not extended"), notices)
        wizarr.close()
        graph.watch.extend(extension(soon))
        assertEquals(listOf("Access was not extended"), notices)
    }

    @Test
    fun takesOldNewsBack() = run {
        graph.watch.look(inFront = false)
        val kai = Person.group(repository.accounts.state.value.value!!).first { it.name == "kai" }
        repository.extendEnding(kai, 90)
        graph.watch.seen(repository, repository.accounts.state.value.value!!)
        assertEquals(emptyList<String>(), notices)

        guests[1].end = soon
        graph.watch.look(inFront = false)
        assertEquals(1, notices.size)
        guests.removeAt(1)
        graph.watch.extend(extension(soon))
        assertEquals(emptyList<String>(), notices)
    }

    @Test
    fun forgetsEverythingWithTheServer() = run {
        graph.watch.look(inFront = false)
        val old = repository
        ExtendWorker.start(app, extension(soon))
        assertEquals(1, jobs.size)
        graph.connections.signOut()
        assertEquals(0, jobs.size)
        assertEquals(emptyList<String>(), notices)

        graph.watch.seen(old, old.accounts.state.value.value!!)
        assertTrue(app.noBackupFilesDir.list().orEmpty().isEmpty())
    }
}
