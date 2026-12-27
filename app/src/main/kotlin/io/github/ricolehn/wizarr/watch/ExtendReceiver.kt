package io.github.ricolehn.wizarr.watch

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.ricolehn.wizarr.data.model.InstantSerializer
import java.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Extension(
    val account: Int,
    @Serializable(InstantSerializer::class) val end: Instant,
    val days: Int,
) {
    override fun toString(): String = Json.encodeToString(this)

    companion object {
        fun of(text: String?): Extension? = text?.let { runCatching { Json.decodeFromString<Extension>(it) }.getOrNull() }
    }
}

class ExtendReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ExtendWorker.start(context, Extension.of(intent.getStringExtra(EXTENSION)) ?: return)
    }

    companion object {
        private const val EXTENSION = "extension"

        fun intent(context: Context, extension: Extension): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                extension.account,
                Intent(context, ExtendReceiver::class.java).putExtra(EXTENSION, extension.toString()),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
    }
}
