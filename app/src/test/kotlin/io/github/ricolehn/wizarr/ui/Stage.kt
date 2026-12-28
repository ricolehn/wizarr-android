package io.github.ricolehn.wizarr.ui

import android.content.Context
import android.os.Looper
import android.text.Layout
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.accessibility.disableAccessibilityChecks
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import coil3.EventListener
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import io.github.ricolehn.wizarr.data.pictures.addPictures
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.io.File
import java.time.Duration
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowBuild

private val language: String? = System.getenv("WIZARR_SHOTS_LANGUAGE")?.ifBlank { null }

internal fun speak() {
    language?.let { RuntimeEnvironment.setQualifiers("+$it") }
}

fun text(@StringRes id: Int, vararg args: Any): String =
    ApplicationProvider.getApplicationContext<Context>().getString(id, *args)

fun plural(@PluralsRes id: Int, count: Int): String =
    ApplicationProvider.getApplicationContext<Context>().resources.getQuantityString(id, count, count)

internal val folder = File("build/outputs/screens" + language?.let { "-$it" }.orEmpty())

internal val always = RoborazziOptions(taskType = com.github.takahirom.roborazzi.RoborazziTaskType.Record)

@OptIn(ExperimentalRoborazziApi::class)
fun ComposeContentTestRule.shoot(name: String) {
    onRoot().captureRoboImage(File(folder, "$name.png"), always)
}

@OptIn(ExperimentalRoborazziApi::class)
fun ComposeContentTestRule.shootAll(name: String) {
    captureScreenRoboImage(File(folder, "$name.png"), always)
}

fun ComposeContentTestRule.accessibilityProblems(scrolls: Boolean = false): String {

    ShadowBuild.setFingerprint("accessibility")
    val found = mutableSetOf<String>()
    val validator = AccessibilityValidator().setThrowExceptionFor(null).setCaptureScreenshots(true)
    validator.addCheckListener { _, results ->
        results
            .filter { it.type == AccessibilityCheckResultType.ERROR || it.type == AccessibilityCheckResultType.WARNING }
            .map { "${it.accessibilityHierarchyCheck.simpleName}: ${it.getMessage(Locale.ENGLISH)} ${it.element?.boundsInScreen}" }
            .filterNot { scrolls && it.startsWith("TextContrast") && ("may be obscured" in it || "only partially visible" in it) }
            .toCollection(found)
    }
    enableAccessibilityChecks(validator)
    onRoot().tryPerformAccessibilityChecks()
    disableAccessibilityChecks()
    return found.joinToString("\n")
}

fun ComposeContentTestRule.textProblems(): List<String> =
    onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { node ->
        val found = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(found)
        found.firstOrNull()?.run {
            val torn = torn()
            when {
                (0 until lineCount).any(::isLineEllipsized) -> "... ${layoutInput.text}"
                cut -> "CUT ${layoutInput.text}"
                torn != null -> "TORN $torn in ${layoutInput.text}"
                lineCount > 2 && layoutInput.constraints.maxWidth < 4 * multiParagraph.height / lineCount -> "THIN ${layoutInput.text}"
                else -> null
            }
        }
    }

private val TextLayoutResult.cut
    get() =
        multiParagraph.didExceedMaxLines ||
            multiParagraph.height > size.height + 1 ||
            (0 until lineCount).any { getLineRight(it) - getLineLeft(it) > size.width + 1 }

private fun TextLayoutResult.torn(): String? {
    val text = layoutInput.text.text
    val space = charArrayOf(' ', '\n', '\u00A0')
    return (0 until lineCount - 1).firstNotNullOfOrNull { line ->
        val end = getLineEnd(line)
        val start = text.lastIndexOfAny(space, end - 1) + 1
        val stop = text.indexOfAny(space, end).let { if (it < 0) text.length else it }
        val word = text.substring(start, maxOf(start, stop))
        when {
            !text[end - 1].isLetterOrDigit() || !text[end].isLetterOrDigit() || hyphen(line) -> null
            word.any { it in "@/_" } || '.' in word.dropLast(1) || word.startsWith("demo-") -> null
            else -> text.substring(start, end) + "|" + text.substring(end, stop)
        }
    }
}

private fun TextLayoutResult.hyphen(line: Int): Boolean {
    fun Any.hidden(name: String): Any? = javaClass.getDeclaredField(name).apply { isAccessible = true }.get(this)
    val paragraph = (multiParagraph.hidden("paragraphInfoList") as List<*>).single()!!.hidden("paragraph")!!
    val layout = paragraph.hidden("layout")!!.hidden("layout") as Layout
    return Layout::class.java.getMethod("getEndHyphenEdit", Int::class.java).invoke(layout, line) != 0
}

fun ComposeContentTestRule.film(name: String, frames: Int, step: Long) {
    repeat(frames) { frame ->
        shoot("$name/%03d".format(frame))
        mainClock.advanceTimeBy(step)
    }
}

fun await(seconds: Int = 10, condition: () -> Boolean) {
    val end = System.nanoTime() + seconds * 1_000_000_000L
    while (true) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5))
        if (condition()) return
        check(System.nanoTime() < end) { "Nothing happened for $seconds seconds" }
        Thread.sleep(5)
    }
}

fun eagerImages(network: Boolean = false) {
    speak()
    val context = ApplicationProvider.getApplicationContext<Context>()
    SingletonImageLoader.setUnsafe(
        ImageLoader.Builder(context)
            .components {
                addPictures()
                add(OkHttpNetworkFetcherFactory())
            }
            .coroutineContext(Dispatchers.Unconfined)
            .fetcherCoroutineContext(if (network) Dispatchers.IO else Dispatchers.Unconfined)
            .eventListener(
                object : EventListener() {
                    override fun onError(request: ImageRequest, result: ErrorResult) {
                        println("Picture failed: ${request.data} ${result.throwable}")
                    }
                }
            )
            .build()
    )
}

@Composable
fun Stage(dark: Boolean = true, content: @Composable () -> Unit) {
    WizarrTheme(darkTheme = dark) {
        Box(Modifier.fillMaxSize().background(WizarrTheme.colors.canvas)) { content() }
    }
}
