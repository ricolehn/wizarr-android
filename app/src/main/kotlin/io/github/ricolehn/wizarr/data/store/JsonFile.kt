package io.github.ricolehn.wizarr.data.store

import android.util.AtomicFile
import io.github.ricolehn.wizarr.data.net.WizarrJson
import java.io.File
import java.io.IOException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException

class JsonFile<T : Any>(file: File, private val serializer: KSerializer<T>) {
    private val file = AtomicFile(file)

    fun read(): T? =
        try {
            WizarrJson.decodeFromString(serializer, file.readFully().decodeToString())
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        }

    fun write(value: T) {
        val stream =
            try {
                file.startWrite()
            } catch (_: IOException) {
                return
            }
        try {
            stream.write(WizarrJson.encodeToString(serializer, value).encodeToByteArray())
            file.finishWrite(stream)
        } catch (_: IOException) {
            file.failWrite(stream)
        }
    }

    fun delete() = file.delete()
}
