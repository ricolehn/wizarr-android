package io.github.ricolehn.wizarr.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.ui.app.Navigator
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import java.net.SocketTimeoutException
import kotlinx.coroutines.runBlocking
import org.junit.Test

class TroubleShots : AppStage() {
    private val timeout = ApiFailure.Offline(ApiFailure.Offline.Kind.Timeout, SocketTimeoutException("timeout"))

    private fun says(vararg texts: Int) = texts.forEach { rule.onAllNodesWithText(text(it)).onFirst().assertIsDisplayed() }

    private fun later(failure: ApiFailure, name: String, vararg texts: Int) {
        open()
        trouble = failure
        runBlocking { repository.refreshAll() }
        settle()
        rule.shoot("trouble-$name")
        says(*texts)
    }

    private fun first(failure: ApiFailure, name: String, vararg texts: Int, dark: Boolean = true, place: Navigator.() -> Unit = {}) {
        trouble = failure
        open(dark, place = place)
        rule.shoot("trouble-$name")
        says(*texts)
    }

    @Test fun gone() { open { jump(Tab.People, Route.Person("nobody@example.com")) }; rule.shoot("trouble-gone"); says(R.string.person_gone) }

    @Test fun homeOffline() = later(timeout, "home-offline", R.string.failure_offline)

    @Test fun homeFromMemory() {
        runBlocking {
            repository.accounts.refresh()
            repository.invites.refresh()
            repository.servers.refresh()
            trouble = timeout
            repository.accounts.refresh()
        }
        first(timeout, "home-memory", R.string.failure_offline, R.string.now_playing_unknown)
    }

    @Test fun homeBlocked() = later(ApiFailure.LocalNetworkBlocked(), "home-blocked", R.string.failure_local, R.string.local_allow)

    @Test fun homeKeyGone() = later(ApiFailure.Unauthorized(), "home-key", R.string.key_rejected, R.string.sign_in)

    @Test fun nothingYet() = first(timeout, "nothing", R.string.failure_timeout, R.string.retry)

    @Test fun nothingYetBlocked() = first(ApiFailure.LocalNetworkBlocked(), "nothing-blocked", R.string.failure_local, R.string.local_allow, dark = false)

    @Test fun people() = first(timeout, "people", R.string.failure_timeout, R.string.retry) { select(Tab.People) }

    @Test fun invites() = first(timeout, "invites", R.string.failure_timeout, R.string.retry) { select(Tab.Invites) }

    @Test fun activity() = first(timeout, "activity", R.string.failure_timeout, R.string.retry) { select(Tab.Activity) }

    @Test fun history() = first(timeout, "history", R.string.failure_timeout, R.string.retry) { jump(Tab.Activity, Route.History()) }

    @Test fun playing() = first(timeout, "playing", R.string.failure_timeout, R.string.retry) { open(Route.Playing("demo-0")) }

    @Test fun play() = first(timeout, "play", R.string.playback_started, R.string.stat_watch_time) { jump(Tab.Activity, latestPlay) }

    @Test fun servers() = first(timeout, "servers", R.string.failure_timeout, R.string.retry) { open(Route.Servers) }

    @Test fun apiKeys() = first(timeout, "keys", R.string.failure_timeout, R.string.retry) { open(Route.ApiKeys) }

    @Test fun newInvite() = first(timeout, "new", R.string.failure_timeout, R.string.retry) { jump(Tab.Invites, Route.NewInvite()) }

    @Test fun person() = first(timeout, "person", R.string.failure_timeout, R.string.retry) { jump(Tab.People, Route.Person("mia@example.com")) }

    @Test fun invite() = first(timeout, "invite", R.string.failure_timeout, R.string.retry) { jump(Tab.Invites, Route.Invite(1)) }

    @Test fun server() = first(timeout, "server", R.string.failure_timeout, R.string.retry) { open(Route.Server(1)) }
}
