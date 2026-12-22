package io.github.ricolehn.wizarr.data.repo

import android.util.AtomicFile
import io.github.ricolehn.wizarr.data.model.Account
import io.github.ricolehn.wizarr.data.model.Invite
import io.github.ricolehn.wizarr.data.model.Library
import io.github.ricolehn.wizarr.data.model.Server
import io.github.ricolehn.wizarr.data.net.WizarrJson
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

@Serializable
data class Snapshot(

    val origin: String,
    val accounts: List<Account>? = null,
    val invites: List<Invite>? = null,
    val servers: List<Server>? = null,
    val libraries: List<Library>? = null,
)

class SnapshotCache(file: File) {
    private val file = AtomicFile(file)
    private val lock = Mutex()

    suspend fun read(origin: String): Snapshot? =
        withContext(Dispatchers.IO) {
            lock.withLock {
                try {
                    WizarrJson.decodeFromString(Snapshot.serializer(), file.readFully().decodeToString())
                        .takeIf { it.origin == origin }
                } catch (_: IOException) {
                    null
                } catch (_: SerializationException) {
                    null
                }
            }
        }

    suspend fun write(snapshot: Snapshot) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val stream =
                    try {
                        file.startWrite()
                    } catch (_: IOException) {
                        return@withLock
                    }
                try {
                    stream.write(WizarrJson.encodeToString(Snapshot.serializer(), snapshot).encodeToByteArray())
                    file.finishWrite(stream)
                } catch (_: IOException) {
                    file.failWrite(stream)
                }
            }
        }

    suspend fun clear() = withContext(Dispatchers.IO) { lock.withLock { file.delete() } }
}
