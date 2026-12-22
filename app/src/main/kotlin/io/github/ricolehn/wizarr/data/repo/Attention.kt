package io.github.ricolehn.wizarr.data.repo

import io.github.ricolehn.wizarr.data.model.Invite
import io.github.ricolehn.wizarr.data.model.InviteStatus
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.PersonStatus
import io.github.ricolehn.wizarr.data.model.Server
import io.github.ricolehn.wizarr.data.model.ServerHealth
import java.time.Duration
import java.time.Instant

sealed interface Attention {
    val key: String

    data class ServerDown(val server: Server) : Attention {
        override val key = "server:${server.id}"
    }

    data class AccessEnding(val person: Person, val expires: Instant) : Attention {
        override val key = "person:${person.key}:${expires.epochSecond}"
    }

    data class InviteEnding(val invite: Invite, val expires: Instant) : Attention {
        override val key = "invite-ending:${invite.code}"
    }

    data class InviteUnused(val invite: Invite, val expired: Instant) : Attention {
        override val key = "invite-unused:${invite.code}"
    }

    companion object {
        private val INVITE_ENDING: Duration = Duration.ofHours(48)
        private val INVITE_UNUSED: Duration = Duration.ofDays(7)

        fun find(
            people: List<Person>,
            invites: List<Invite>,
            servers: List<Server>,
            health: Map<Int, ServerHealth>,
            now: Instant,
        ): List<Attention> = buildList {
            servers.filter { health[it.id]?.reachable == false }.forEach { add(ServerDown(it)) }
            people
                .filter { it.status(now) == PersonStatus.Expiring }
                .sortedBy { it.expires }
                .forEach { person -> person.expires?.let { add(AccessEnding(person, it)) } }
            val unused = invites.filter { it.expires != null && !it.unlimitedUses && it.placesUsed == 0 && it.usedAt == null }
            unused
                .filter { it.statusAt(now) == InviteStatus.Pending && Duration.between(now, it.expires) <= INVITE_ENDING }
                .sortedBy { it.expires }
                .forEach { add(InviteEnding(it, it.expires!!)) }
            unused
                .filter { it.statusAt(now) == InviteStatus.Expired && Duration.between(it.expires, now) <= INVITE_UNUSED }
                .sortedByDescending { it.expires }
                .forEach { add(InviteUnused(it, it.expires!!)) }
        }
    }
}
