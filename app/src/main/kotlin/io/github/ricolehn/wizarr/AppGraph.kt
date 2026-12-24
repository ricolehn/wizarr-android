package io.github.ricolehn.wizarr

import android.app.Application
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import coil3.SingletonImageLoader
import io.github.ricolehn.wizarr.data.net.LocalNetworkGuard
import io.github.ricolehn.wizarr.data.net.Networks
import io.github.ricolehn.wizarr.data.net.Probe
import io.github.ricolehn.wizarr.data.net.baseHttpClient
import io.github.ricolehn.wizarr.data.repo.ConnectionManager
import io.github.ricolehn.wizarr.data.repo.SnapshotCache
import io.github.ricolehn.wizarr.data.store.AppSettings
import io.github.ricolehn.wizarr.data.store.ConnectionStore
import io.github.ricolehn.wizarr.data.store.KeystoreSecretBox
import io.github.ricolehn.wizarr.data.store.SecretBox
import io.github.ricolehn.wizarr.data.store.SettingsStore
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.invites.sharedPictures
import io.github.ricolehn.wizarr.ui.lock.AppLock
import io.github.ricolehn.wizarr.watch.Watch
import io.github.ricolehn.wizarr.widget.WidgetStore
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

class AppGraph(app: Application, secrets: SecretBox = KeystoreSecretBox()) {
    val scope =
        CoroutineScope(
            SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, error -> Log.e("Wizarr", "Background job failed", error) }
        )
    val http: OkHttpClient by lazy { baseHttpClient(LocalNetworkGuard(app)) }
    private val networks = Networks(app)

    private fun preferences(name: String) =
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope,
        ) {
            context.preferencesDataStoreFile(name)
        }

    val context: Context = app

    val settings = SettingsStore(preferences("settings"))

    val knownSettings: StateFlow<AppSettings?> = settings.settings.stateIn(scope, SharingStarted.Eagerly, null)

    val connections =
        ConnectionManager(
            client = http,
            store = ConnectionStore(preferences("connection"), secrets),
            cache = SnapshotCache(app.noBackupFilesDir.resolve("snapshot.json")),
            scope = scope,
            keyName = "Wizarr for Android (${Build.MODEL})".take(80),
            onForget = {
                settings.forgetServer()
                watch.forget()
                widgetStore.clear()
                clearImageCaches()
            },
            networks = networks.arrivals,
        )

    private suspend fun clearImageCaches() =
        withContext(Dispatchers.IO) {
            SingletonImageLoader.get(context).run {
                memoryCache?.clear()
                diskCache?.clear()
            }
            context.sharedPictures.deleteRecursively()
        }

    val probe = Probe(http, app)

    val widgetStore = WidgetStore(app, app.noBackupFilesDir.resolve("widget.json"))

    val watch = Watch(app, this, app.noBackupFilesDir.resolve("watch.json"))

    val lock = AppLock()

    val wanted = MutableStateFlow<Route?>(null)

    var inFront = false
        internal set

    init {
        scope.launch { connections.start() }
    }

    companion object {
        fun of(context: Context): AppGraph = (context.applicationContext as WizarrApp).graph
    }
}
