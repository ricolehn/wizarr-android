package io.github.ricolehn.wizarr.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.core.net.toUri
import io.github.ricolehn.wizarr.BuildConfig
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.demo.DemoBackend
import io.github.ricolehn.wizarr.data.net.LocalNetwork
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.LocalSettings
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object Links {
    const val PRIVACY = BuildConfig.DOCS_URL + "/PRIVACY.md"
    const val DATA_DELETION = BuildConfig.DOCS_URL + "/DATA_DELETION.md"
    const val SOURCE = BuildConfig.SOURCE_URL
    const val WIZARR = "https://github.com/wizarrrr/wizarr"
    const val WIZARR_DOCS = "https://docs.wizarr.dev"
}

class GuestLinks(private val base: HttpUrl) {

    val onlyAtHome: Boolean = LocalNetwork.looksLocal(base.host)

    fun to(path: String): String = (base.resolve(path.trimStart('/')) ?: base).toString()
}

@Composable
fun rememberGuestLinks(): GuestLinks {
    val own = LocalRepository.current.baseUrl
    val public = LocalSettings.current.publicAddress
    return remember(own, public) { GuestLinks(public?.toHttpUrlOrNull() ?: own ?: DemoBackend.URL.toHttpUrl()) }
}

fun Context.shareText(text: String, title: String? = null) {
    val send =
        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text).apply {
            if (title != null) putExtra(Intent.EXTRA_TITLE, title)
        }
    startActivity(Intent.createChooser(send, title))
}

fun Context.copyText(label: String, text: String, secret: Boolean = false): Boolean {
    val clip = ClipData.newPlainText(label, text)
    if (secret) {
        clip.description.extras =
            PersistableBundle().apply {
                putBoolean(if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE", true)
            }
    }
    getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    return Build.VERSION.SDK_INT >= 33
}

fun Context.openSettings(page: Intent) {
    for (intent in listOf(page, Intent(Settings.ACTION_SETTINGS))) {
        try {
            return startActivity(intent)
        } catch (_: ActivityNotFoundException) {

        } catch (_: SecurityException) {

        }
    }
}

val Context.asPackage: Uri
    get() = Uri.fromParts("package", packageName, null)

fun Context.openLink(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.no_browser, Toast.LENGTH_LONG).show()
    }
}
