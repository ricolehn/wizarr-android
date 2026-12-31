package io.github.ricolehn.wizarr.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.ui.activity.ActivityScreen
import io.github.ricolehn.wizarr.ui.activity.HistoryScreen
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.LocalSceneScope
import io.github.ricolehn.wizarr.ui.home.HomeScreen
import io.github.ricolehn.wizarr.ui.invites.InviteScreen
import io.github.ricolehn.wizarr.ui.invites.InvitesScreen
import io.github.ricolehn.wizarr.ui.invites.NewInviteScreen
import io.github.ricolehn.wizarr.ui.people.PeopleScreen
import io.github.ricolehn.wizarr.ui.people.PersonScreen
import io.github.ricolehn.wizarr.ui.playback.PlayScreen
import io.github.ricolehn.wizarr.ui.playback.PlayingScreen
import io.github.ricolehn.wizarr.ui.servers.ServerScreen
import io.github.ricolehn.wizarr.ui.servers.ServersScreen
import io.github.ricolehn.wizarr.ui.settings.AboutScreen
import io.github.ricolehn.wizarr.ui.settings.AdminsScreen
import io.github.ricolehn.wizarr.ui.settings.KeysScreen
import io.github.ricolehn.wizarr.ui.settings.LicencesScreen
import io.github.ricolehn.wizarr.ui.settings.LookScreen
import io.github.ricolehn.wizarr.ui.settings.NotificationsScreen
import io.github.ricolehn.wizarr.ui.settings.SettingsScreen
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

private val PeopleList = list("people") { Placeholder(R.drawable.ic_group, stringResource(R.string.people_choose)) }
private val PeopleDetail = detail("people")
private val InvitesList = list("invites") { Placeholder(R.drawable.ic_local_activity, stringResource(R.string.invites_choose)) }
private val InvitesDetail = detail("invites")
private val ServersList = list("servers") { Placeholder(R.drawable.ic_dns, stringResource(R.string.servers_choose)) }
private val ServersDetail = detail("servers")
private val SettingsList = list("settings") { Placeholder(R.drawable.ic_settings, stringResource(R.string.settings_choose)) }
private val SettingsDetail = detail("settings")

internal fun screen(tab: Tab, route: Route, stack: List<Route>, repository: WizarrRepository): NavEntry<Route> {
    val under = stack.getOrNull(stack.indexOf(route) - 1)
    val grows = route is Route.NewInvite && (under == Route.Home || under == Route.Invites)
    val metadata = buildMap {
        if (route.isRoot) put(ROOT, true)
        when (route) {
            Route.People -> putAll(PeopleList)
            is Route.Person -> if (tab == Tab.People) putAll(PeopleDetail)
            Route.Invites -> putAll(InvitesList)
            is Route.Invite -> {
                if (tab == Tab.Invites) putAll(InvitesDetail)
                if (route.fresh) putAll(PrintsTicket)
            }
            is Route.NewInvite -> if (grows) putAll(GrowsFromButton)
            Route.Servers -> putAll(ServersList)

            is Route.Server -> if (Route.Servers in stack) putAll(ServersDetail)
            Route.Settings -> putAll(SettingsList)
            Route.Look, Route.Notifications, Route.About, Route.ApiKeys, Route.Admins -> if (Route.Settings in stack) putAll(SettingsDetail)
            else -> {}
        }
    }
    return NavEntry(route, contentKey(tab, route), metadata) { key ->
        CompositionLocalProvider(
            LocalTab provides tab,
            LocalRoute provides route,
            LocalRepository provides repository,

            LocalSceneScope provides if (besideList) null else LocalNavAnimatedContentScope.current,
        ) {
            val scope = LocalNavAnimatedContentScope.current
            val navigator = LocalNavigator.current
            val home = LocalButtonPlace.current.takeIf { grows }
            val isCovered = { route !is Route.NewInvite && stack.last() is Route.NewInvite }
            if (besideList) Box(Modifier.takesTurns(scope) { faded -> if (faded && !isCovered()) Rect.Zero else null }) { Screen(key) }
            else LeavingCard(scope, { stack.last() == under || home == null && navigator.tab != tab }, isCovered, home) { Screen(key) }
        }
    }
}

@Composable
private fun Screen(route: Route) {
    when (route) {
        Route.Home -> HomeScreen()
        Route.People -> PeopleScreen()
        is Route.Person -> PersonScreen(route.key)
        Route.Invites -> InvitesScreen()
        is Route.Invite -> InviteScreen(route)
        is Route.NewInvite -> NewInviteScreen(route)
        Route.Activity -> ActivityScreen()
        is Route.History -> HistoryScreen(route)
        is Route.Playing -> PlayingScreen(route.id)
        is Route.Play -> PlayScreen(route.event)
        Route.Servers -> ServersScreen()
        is Route.Server -> ServerScreen(route.id)
        Route.Settings -> SettingsScreen()
        Route.Look -> LookScreen()
        Route.Notifications -> NotificationsScreen()
        Route.About -> AboutScreen()
        Route.ApiKeys -> KeysScreen()
        Route.Admins -> AdminsScreen()
        Route.Licences -> LicencesScreen()
    }
}

@Composable
private fun Placeholder(icon: Int, text: String) {
    Box(Modifier.fillMaxSize().background(WizarrTheme.colors.canvas), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Glyph(icon, size = 40.dp, tint = WizarrTheme.colors.fgSubtle)
            Text(text, style = MaterialTheme.typography.bodyLarge, color = WizarrTheme.colors.fgSubtle)
        }
    }
}
