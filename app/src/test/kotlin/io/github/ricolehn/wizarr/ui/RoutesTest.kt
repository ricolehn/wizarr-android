package io.github.ricolehn.wizarr.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.model.Place
import io.github.ricolehn.wizarr.data.net.PlayDto
import io.github.ricolehn.wizarr.data.net.WizarrJson
import io.github.ricolehn.wizarr.data.upstream
import io.github.ricolehn.wizarr.ui.app.Navigator
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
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

    @Test
    fun besideAListThereIsOnePage() {
        val navigator = Navigator(mutableStateOf(Tab.Home), Tab.entries.associateWith { mutableStateListOf(it.root) })
        navigator.open(Route.Settings)
        navigator.openBeside(Route.Settings, Route.About)
        navigator.open(Route.Licences)
        navigator.openBeside(Route.Settings, Route.Look)
        assertEquals(listOf(Route.Home, Route.Settings, Route.Look), navigator.stack(Tab.Home).toList())

        navigator.backFrom(Route.Settings)
        navigator.openBeside(Route.Settings, Route.Look)
        assertEquals("the list is gone, the root stays", listOf(Route.Home, Route.Look), navigator.stack(Tab.Home).toList())
    }
}
