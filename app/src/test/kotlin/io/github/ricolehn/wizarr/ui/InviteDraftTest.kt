package io.github.ricolehn.wizarr.ui

import io.github.ricolehn.wizarr.data.model.Library
import io.github.ricolehn.wizarr.data.model.Server
import io.github.ricolehn.wizarr.data.model.ServerType
import io.github.ricolehn.wizarr.ui.invites.InviteDraft
import io.github.ricolehn.wizarr.ui.invites.libraryIds
import org.junit.Assert.assertEquals
import org.junit.Test

class InviteDraftTest {
    private val cinema = Server(1, "Cinema", ServerType.Jellyfin, "http://one", null, true, false, false, false)
    private val cabin = Server(2, "Cabin", ServerType.Emby, "http://two", null, true, false, false, false)
    private val offered = listOf(library(1, 1), library(2, 1), library(3, 1), library(4, 2), library(5, 2))

    private fun library(id: Int, server: Int) = Library(id, "Library $id", server, null, true)

    private fun named(vararg libraries: Int, servers: List<Server> = listOf(cinema, cabin)) =
        InviteDraft(libraries = libraries.toSet()).libraryIds(servers, offered.filter { one -> servers.any { it.id == one.serverId } })

    @Test
    fun nothingChosenMeansEverything() = assertEquals(emptyList<Int>(), named())

    @Test
    fun everySingleOneMeansEverything() = assertEquals(emptyList<Int>(), named(1, 2, 3))

    @Test
    fun aLimitOnOneServerNamesTheLibrariesOfTheOther() = assertEquals(listOf(2, 4, 5), named(2))

    @Test
    fun limitsOnBothServers() = assertEquals(listOf(1, 3, 5), named(1, 3, 5))

    @Test
    fun choicesOnAnotherServerDoNotCount() {
        assertEquals(emptyList<Int>(), named(4, servers = listOf(cinema)))
        assertEquals(listOf(1), named(1, 4, servers = listOf(cinema)))
    }
}
