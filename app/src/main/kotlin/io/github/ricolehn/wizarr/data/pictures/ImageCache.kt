package io.github.ricolehn.wizarr.data.pictures

import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

sealed interface ImageResult {
    class Found(
        val bytes: ByteArray,
        val isFallback: Boolean = false,
        val fromCache: Boolean = false,
    ) : ImageResult

    data object Missing : ImageResult

    data object Unavailable : ImageResult
}

class ImageCache(
    private val disk: DiskCache?,
    private val memory: MemoryCache?,
    private val downscale: suspend (ByteArray) -> ByteArray = { it },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    class Entry(
        val result: ImageResult,
        val age: Duration,
        val searchHash: Int,
    )

    fun read(name: String): Entry? {
        if (disk == null) return null
        return try {
            disk.openSnapshot(name)?.use { snapshot ->
                val parts = disk.fileSystem.read(snapshot.metadata) { readUtf8() }.split(' ')
                val kind = parts[0]
                val savedAt = parts[1].toLong()
                val searchHash = parts[2].toInt()
                val result =
                    if (kind == KIND_MISSING) ImageResult.Missing
                    else ImageResult.Found(
                        bytes = disk.fileSystem.read(snapshot.data) { readByteArray() },
                        isFallback = kind == KIND_FALLBACK,
                        fromCache = true,
                    )
                Entry(result, (clock() - savedAt).coerceAtLeast(0).milliseconds, searchHash)
            }
        } catch (_: IOException) {
            null
        } catch (_: RuntimeException) {
            null
        }
    }

    suspend fun write(name: String, result: ImageResult, searchHash: Int = 0) {
        val kind =
            when (result) {
                is ImageResult.Found -> if (result.isFallback) KIND_FALLBACK else KIND_EXACT
                ImageResult.Missing -> KIND_MISSING
                ImageResult.Unavailable -> return
            }
        val raw = (result as? ImageResult.Found)?.bytes
        val bytes = raw?.let { if (it.size > MAX_RAW_BYTES) resize(it) else it }
        val editor = disk?.openEditor(name) ?: return
        try {
            disk.fileSystem.write(editor.metadata) { writeUtf8("$kind ${clock()} $searchHash") }
            disk.fileSystem.write(editor.data) { if (bytes != null) write(bytes) }
            editor.commit()
        } catch (_: IOException) {
            editor.abort()
        }
    }

    fun evictMemory(name: String) {
        memory?.remove(MemoryCache.Key(name))
    }

    private suspend fun resize(bytes: ByteArray): ByteArray =
        try {
            downscale(bytes)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            bytes
        }

    private companion object {
        const val KIND_EXACT = "exact"
        const val KIND_FALLBACK = "fallback"
        const val KIND_MISSING = "missing"
        const val MAX_RAW_BYTES = 160_000
    }
}
