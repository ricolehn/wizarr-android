package io.github.ricolehn.wizarr.data.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.ricolehn.wizarr.data.net.SessionCookies
import io.github.ricolehn.wizarr.data.net.WizarrJson
import kotlinx.coroutines.flow.first
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer

sealed interface Connection {
    data object None : Connection

    data object Demo : Connection

    data class Server(
        val url: String,
        val apiKey: String,
        val cookies: List<SessionCookies.Stored> = emptyList(),

        val displayName: String? = null,
        val username: String? = null,

        val ownsKey: Boolean = false,
        val keyName: String? = null,
    ) : Connection {
        override fun toString() = "Server($url)"
    }
}

class ConnectionStore(private val store: DataStore<Preferences>, private val secrets: SecretBox) {
    @Serializable
    private class Saved(
        val url: String,
        val displayName: String? = null,
        val username: String? = null,
        val ownsKey: Boolean = false,
        val keyName: String? = null,
        val demo: Boolean = false,
    )

    suspend fun load(): Connection {
        val prefs = store.data.first()
        val saved = prefs[CONNECTION]?.let { decode(Saved.serializer(), it) } ?: return Connection.None
        if (saved.demo) return Connection.Demo
        val key = prefs[API_KEY]?.let(secrets::open) ?: return Connection.None
        return Connection.Server(
            saved.url,
            key,
            cookies(),
            saved.displayName,
            saved.username,
            saved.ownsKey,
            saved.keyName,
        )
    }

    suspend fun save(connection: Connection) {
        store.edit { prefs ->
            prefs.remove(API_KEY)
            prefs.remove(COOKIES)
            when (connection) {
                Connection.None -> prefs.remove(CONNECTION)
                Connection.Demo ->
                    prefs[CONNECTION] = WizarrJson.encodeToString(Saved.serializer(), Saved(url = "", demo = true))
                is Connection.Server -> {
                    val saved =
                        Saved(
                            connection.url,
                            connection.displayName,
                            connection.username,
                            connection.ownsKey,
                            connection.keyName,
                        )
                    prefs[CONNECTION] = WizarrJson.encodeToString(Saved.serializer(), saved)
                    prefs[API_KEY] = secrets.seal(connection.apiKey)
                    if (connection.cookies.isNotEmpty()) prefs[COOKIES] = seal(connection.cookies)
                }
            }
        }
    }

    suspend fun saveCookies(cookies: List<SessionCookies.Stored>) {
        store.edit { prefs ->
            if (prefs[API_KEY] == null || cookies.isEmpty()) prefs.remove(COOKIES) else prefs[COOKIES] = seal(cookies)
        }
    }

    suspend fun cookies(): List<SessionCookies.Stored> =
        store.data.first()[COOKIES]?.let(secrets::open)?.let { decode(COOKIE_LIST, it) }.orEmpty()

    suspend fun clear() {
        save(Connection.None)
        secrets.forget()
    }

    private fun seal(cookies: List<SessionCookies.Stored>) =
        secrets.seal(WizarrJson.encodeToString(COOKIE_LIST, cookies))

    private fun <T> decode(type: KSerializer<T>, text: String): T? =
        try {
            WizarrJson.decodeFromString(type, text)
        } catch (_: SerializationException) {
            null
        }

    private companion object {
        val CONNECTION = stringPreferencesKey("connection")
        val API_KEY = stringPreferencesKey("api_key")
        val COOKIES = stringPreferencesKey("cookies")
        val COOKIE_LIST = ListSerializer(SessionCookies.Stored.serializer())
    }
}
