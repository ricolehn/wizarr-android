package io.github.ricolehn.wizarr.data.store

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.ricolehn.wizarr.data.net.WizarrJson
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

enum class ThemeMode { System, Light, Dark }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = false,
    val appLock: Boolean = false,
    val notifyJoined: Boolean = false,
    val notifyExpiring: Boolean = false,
    val notifyServers: Boolean = false,

    val publicAddress: String? = null,

    val lastInvite: InviteHabits = InviteHabits(),

    val dismissed: Set<String> = emptySet(),
) {
    val notifies: Boolean
        get() = notifyJoined || notifyExpiring || notifyServers
}

@Serializable
data class InviteHabits(
    val serverIds: List<Int> = emptyList(),
    val validDays: Int? = 7,
    val accessDays: Int? = null,
)

class SettingsStore(private val store: DataStore<Preferences>) {
    val settings: Flow<AppSettings> =
        store.data
            .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
            .map { prefs ->
                AppSettings(
                    theme = ThemeMode.entries.firstOrNull { it.name == prefs[THEME] } ?: ThemeMode.System,
                    dynamicColor = prefs[DYNAMIC] ?: false,
                    appLock = prefs[LOCK] ?: false,
                    notifyJoined = prefs[NOTIFY_JOINED] ?: false,
                    notifyExpiring = prefs[NOTIFY_EXPIRING] ?: false,
                    notifyServers = prefs[NOTIFY_SERVERS] ?: false,
                    publicAddress = prefs[PUBLIC_ADDRESS],
                    lastInvite = prefs[LAST_INVITE]?.let(::habits) ?: InviteHabits(),
                    dismissed = prefs[DISMISSED].orEmpty(),
                )
            }
            .distinctUntilChanged()

    suspend fun setTheme(mode: ThemeMode) = put { it[THEME] = mode.name }

    suspend fun setDynamicColor(on: Boolean) = put { it[DYNAMIC] = on }

    suspend fun setAppLock(on: Boolean) = put { it[LOCK] = on }

    suspend fun setNotifyJoined(on: Boolean) = put { it[NOTIFY_JOINED] = on }

    suspend fun setNotifyExpiring(on: Boolean) = put { it[NOTIFY_EXPIRING] = on }

    suspend fun setNotifyServers(on: Boolean) = put { it[NOTIFY_SERVERS] = on }

    suspend fun setPublicAddress(address: String?) = put { prefs ->
        if (address == null) prefs.remove(PUBLIC_ADDRESS) else prefs[PUBLIC_ADDRESS] = address
    }

    suspend fun setLastInvite(habits: InviteHabits) = put { it[LAST_INVITE] = WizarrJson.encodeToString(InviteHabits.serializer(), habits) }

    private fun habits(text: String): InviteHabits? =
        try {
            WizarrJson.decodeFromString(InviteHabits.serializer(), text)
        } catch (_: SerializationException) {
            null
        }

    suspend fun dismiss(key: String) = put { it[DISMISSED] = it[DISMISSED].orEmpty() + key }

    suspend fun keepDismissed(valid: Set<String>) = put { prefs ->
        val kept = prefs[DISMISSED].orEmpty() intersect valid
        if (kept.isEmpty()) prefs.remove(DISMISSED) else prefs[DISMISSED] = kept
    }

    suspend fun forgetServer() = put { prefs ->
        listOf(DISMISSED, PUBLIC_ADDRESS, LAST_INVITE, NOTIFY_JOINED, NOTIFY_EXPIRING, NOTIFY_SERVERS).forEach { prefs.remove(it) }
    }

    private suspend fun put(change: (MutablePreferences) -> Unit) {
        try {
            store.edit { change(it) }
        } catch (error: IOException) {
            Log.w("Wizarr", "A setting could not be saved", error)
        }
    }

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val LOCK = booleanPreferencesKey("app_lock")
        val NOTIFY_JOINED = booleanPreferencesKey("notify_joined")
        val NOTIFY_EXPIRING = booleanPreferencesKey("notify_expiring")
        val NOTIFY_SERVERS = booleanPreferencesKey("notify_servers")
        val PUBLIC_ADDRESS = stringPreferencesKey("public_address")
        val LAST_INVITE = stringPreferencesKey("last_invite")
        val DISMISSED = stringSetPreferencesKey("dismissed")
    }
}
