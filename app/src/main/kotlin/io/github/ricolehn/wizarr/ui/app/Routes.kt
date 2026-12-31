package io.github.ricolehn.wizarr.ui.app

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.NavKey
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.WatchEvent
import io.github.ricolehn.wizarr.data.net.WizarrJson
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer

@Serializable
sealed interface Route : NavKey {
    @Serializable @SerialName("home") data object Home : Route

    @Serializable @SerialName("people") data object People : Route

    @Serializable @SerialName("invites") data object Invites : Route

    @Serializable @SerialName("activity") data object Activity : Route

    @Serializable @SerialName("person") data class Person(val key: String) : Route

    @Serializable @SerialName("invite") data class Invite(val id: Int, val fresh: Boolean = false) : Route

    @Serializable @SerialName("new-invite") data class NewInvite(val like: Int? = null) : Route

    @Serializable @SerialName("history") data class History(val search: String = "") : Route

    @Serializable @SerialName("playing") data class Playing(val id: String) : Route

    @Serializable @SerialName("play") data class Play(val event: WatchEvent) : Route

    @Serializable @SerialName("servers") data object Servers : Route

    @Serializable @SerialName("server") data class Server(val id: Int) : Route

    @Serializable @SerialName("settings") data object Settings : Route

    @Serializable @SerialName("look") data object Look : Route

    @Serializable @SerialName("notifications") data object Notifications : Route

    @Serializable @SerialName("about") data object About : Route

    @Serializable @SerialName("api-keys") data object ApiKeys : Route

    @Serializable @SerialName("admins") data object Admins : Route

    @Serializable @SerialName("licences") data object Licences : Route
}

enum class Tab(val root: Route, @StringRes val label: Int, @DrawableRes val icon: Int, @DrawableRes val filled: Int) {
    Home(Route.Home, R.string.tab_home, R.drawable.ic_home, R.drawable.ic_home_filled),
    People(Route.People, R.string.tab_people, R.drawable.ic_group, R.drawable.ic_group_filled),
    Invites(Route.Invites, R.string.tab_invites, R.drawable.ic_confirmation_number, R.drawable.ic_confirmation_number_filled),
    Activity(Route.Activity, R.string.tab_activity, R.drawable.ic_monitoring, R.drawable.ic_monitoring_filled),
}

val Route.isRoot: Boolean
    get() = Tab.entries.any { it.root == this }

@Stable
class Navigator(current: MutableState<Tab>, private val stacks: Map<Tab, SnapshotStateList<Route>>) {
    var tab by current
        private set

    private val reselections = MutableSharedFlow<Tab>(extraBufferCapacity = 1)

    val reselected: SharedFlow<Tab> = reselections.asSharedFlow()

    val current: Route
        get() = stack(tab).last()

    fun stack(tab: Tab): SnapshotStateList<Route> = stacks.getValue(tab)

    fun open(route: Route) {
        val stack = stack(tab)
        val index = stack.indexOf(route)
        when {

            index >= 0 -> stack.removeRange(index + 1, stack.size)

            stack.last()::class == route::class -> stack[stack.lastIndex] = route
            else -> stack.add(route)
        }
    }

    fun openBeside(list: Route, route: Route) {
        val stack = stack(tab)
        val index = stack.indexOf(list)
        if (index >= 0) stack.removeRange(index + 1, stack.size)
        open(route)
    }

    fun select(tab: Tab) {
        if (this.tab != tab) {
            this.tab = tab
        } else {
            val stack = stack(tab)
            if (stack.size > 1) stack.removeRange(1, stack.size) else reselections.tryEmit(tab)
        }
    }

    fun jump(tab: Tab, route: Route? = null) {
        val stack = stack(tab)
        if (stack.size > 1) stack.removeRange(1, stack.size)
        if (route != null) stack.add(route)
        this.tab = tab
    }

    fun arrive(route: Route) {
        when (route) {
            Route.Home, Route.People, Route.Invites, Route.Activity -> jump(Tab.entries.first { it.root == route })
            is Route.Person -> jump(Tab.People, route)
            is Route.Invite, is Route.NewInvite -> jump(Tab.Invites, route)
            is Route.History, is Route.Play -> jump(Tab.Activity, route)
            else -> jump(Tab.Home, route)
        }
    }

    fun back() {
        val stack = stack(tab)
        if (stack.size > 1) stack.removeAt(stack.lastIndex) else tab = Tab.Home
    }

    fun backFrom(route: Route) {
        val stack = stack(tab)
        val index = stack.lastIndexOf(route)
        if (index > 0) stack.removeRange(index, stack.size)
    }

    fun leave(route: Route) {
        stacks.values.forEach { stack -> if (stack.size > 1) stack.remove(route) }
    }

    fun replace(route: Route, next: Route) {
        val stack = stack(tab)
        val index = stack.lastIndexOf(route)
        if (index > 0) stack[index] = next else open(next)
    }
}

private val RouteListSaver =
    Saver<SnapshotStateList<Route>, String>(
        save = { WizarrJson.encodeToString(ListSerializer(Route.serializer()), it.toList()) },
        restore = { text ->
            try {
                mutableStateListOf<Route>().apply { addAll(WizarrJson.decodeFromString(ListSerializer(Route.serializer()), text)) }
                    .takeIf { it.isNotEmpty() }
            } catch (_: SerializationException) {
                null
            }
        },
    )

@Composable
fun rememberNavigator(): Navigator {
    val tab = rememberSaveable { mutableStateOf(Tab.Home) }
    val stacks = Tab.entries.associateWith { rememberSaveable(saver = RouteListSaver) { mutableStateListOf(it.root) } }
    return remember { Navigator(tab, stacks) }
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator") }
