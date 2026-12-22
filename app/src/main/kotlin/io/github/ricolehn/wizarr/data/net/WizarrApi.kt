package io.github.ricolehn.wizarr.data.net

import io.github.ricolehn.wizarr.data.model.Account
import io.github.ricolehn.wizarr.data.model.Admin
import io.github.ricolehn.wizarr.data.model.ApiKey
import io.github.ricolehn.wizarr.data.model.CreatedKey
import io.github.ricolehn.wizarr.data.model.Invite
import io.github.ricolehn.wizarr.data.model.Library
import io.github.ricolehn.wizarr.data.model.LibraryAccess
import io.github.ricolehn.wizarr.data.model.ListedPerson
import io.github.ricolehn.wizarr.data.model.NewInvite
import io.github.ricolehn.wizarr.data.model.NowPlaying
import io.github.ricolehn.wizarr.data.model.Overview
import io.github.ricolehn.wizarr.data.model.Permission
import io.github.ricolehn.wizarr.data.model.PersonDetails
import io.github.ricolehn.wizarr.data.model.ResetLink
import io.github.ricolehn.wizarr.data.model.Server
import io.github.ricolehn.wizarr.data.model.ServerHealth
import io.github.ricolehn.wizarr.data.model.TopPerson
import io.github.ricolehn.wizarr.data.model.TopTitle
import io.github.ricolehn.wizarr.data.model.Totals
import io.github.ricolehn.wizarr.data.model.WatchEvent
import java.time.Instant

data class Window(val start: Instant?, val end: Instant)

interface WizarrApi {
    suspend fun version(): String

    suspend fun overview(): Overview

    suspend fun accounts(): List<Account>

    suspend fun setExpiry(accountId: Int, expires: Instant?): Instant?

    suspend fun enable(accountId: Int)

    suspend fun disable(accountId: Int)

    suspend fun deleteAccount(accountId: Int)

    suspend fun resetPassword(accountId: Int): ResetLink

    suspend fun invites(): List<Invite>

    suspend fun createInvite(invite: NewInvite): Invite

    suspend fun deleteInvite(id: Int)

    suspend fun servers(): List<Server>

    suspend fun libraries(): List<Library>

    suspend fun apiKeys(): List<ApiKey>

    suspend fun deleteApiKey(id: Int)

    suspend fun admins(): List<Admin>

    suspend fun totals(window: Window, username: String? = null): Totals

    suspend fun topPeople(window: Window, limit: Int): List<TopPerson>

    suspend fun topTitles(window: Window, limit: Int, username: String? = null): List<TopTitle>
}

interface WizarrSession {

    suspend fun createApiKey(name: String): CreatedKey

    suspend fun nowPlaying(): List<NowPlaying>

    suspend fun health(): Map<Int, ServerHealth>

    suspend fun people(): Map<Int, ListedPerson>

    suspend fun person(accountId: Int): PersonDetails

    suspend fun libraryAccess(accountId: Int): LibraryAccess

    suspend fun setLibraries(accountId: Int, libraryIds: Set<Int>)

    suspend fun setPermission(accountId: Int, permission: Permission, allowed: Boolean)

    suspend fun history(days: Int): List<WatchEvent>
}
