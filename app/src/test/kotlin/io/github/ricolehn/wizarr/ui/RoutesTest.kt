package io.github.ricolehn.wizarr.ui

import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.model.Place
import io.github.ricolehn.wizarr.data.net.PlayDto
import io.github.ricolehn.wizarr.data.net.WizarrJson
import io.github.ricolehn.wizarr.data.upstream
import io.github.ricolehn.wizarr.ui.app.Route
import java.time.Instant
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutesTest {
    private val routes = ListSerializer(Route.serializer())

    @Test
    fun aPlayOutlivesTheProcess() {
        val plays = WizarrJson.decodeFromString(ListSerializer(PlayDto.serializer()), upstream("history.json")).mapNotNull { it.toModel() }
        val places =
            listOf(
                Place.Kept("show|Harbor Nine"),
                Place.Web("https://example.com/a.png", standIn = true),
                Place.OnServer(1, "/Items/1"),
                Place.OnPage(1, "Harbor Nine", Instant.EPOCH),
                Place.InHistory("Harbor Nine", null, 30),
                Place.FaceOf(1),
            )
        val stack = plays.map(Route::Play) + Route.Play(plays.first().copy(poster = Picture("all", places, alias = "one"))) + Route.Playing("Plex:1:olivia")
        assertTrue(plays.isNotEmpty())
        assertEquals(stack, WizarrJson.decodeFromString(routes, WizarrJson.encodeToString(routes, stack)))
    }
}
