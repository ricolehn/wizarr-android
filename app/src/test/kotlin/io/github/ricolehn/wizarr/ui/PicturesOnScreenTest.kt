package io.github.ricolehn.wizarr.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.model.Place
import io.github.ricolehn.wizarr.data.pictures.PictureLoader
import io.github.ricolehn.wizarr.ui.components.Face
import io.github.ricolehn.wizarr.ui.components.LocalPictures
import io.github.ricolehn.wizarr.ui.components.Poster
import io.github.ricolehn.wizarr.ui.components.rememberPictures
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = PHONE, application = Application::class)
class PicturesOnScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val server = MockWebServer()
    private val asked = AtomicInteger()
    @Volatile private var works = true

    private val pictures by lazy { PictureLoader(OkHttpClient(), scope, servers = { emptyList() }, history = { emptyList() }, page = { null }) }

    private val picture by lazy { Picture("red ${System.nanoTime()}", Place.Web(server.url("/red.png").toString())) }
    private var shown by mutableStateOf(true)

    @Before
    fun start() {
        eagerImages(network = true)
        val red = BufferedImage(60, 90, BufferedImage.TYPE_INT_RGB).apply { createGraphics().run { color = Color.RED; fillRect(0, 0, 60, 90) } }
        val png = ByteArrayOutputStream().also { ImageIO.write(red, "png", it) }.toByteArray()
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    asked.incrementAndGet()
                    if (!works) return MockResponse(503)
                    return MockResponse.Builder().setHeader("Content-Type", "image/png").body(Buffer().write(png)).build()
                }
            }
        server.start()
    }

    @After
    fun stop() {
        scope.cancel()
        server.close()
    }

    private fun open(count: Int = 1) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Stage {
                CompositionLocalProvider(LocalPictures provides rememberPictures(pictures)) {
                    if (shown) {
                        Row {
                            Face("Olivia", picture, size = 100.dp)
                            repeat(count) { Poster(picture, Modifier.size(100.dp, 150.dp)) }
                        }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    private fun pause(millis: Long) {
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(millis)
    }

    private fun look(): BufferedImage {
        val name = "pictures"
        rule.shoot(name)
        return ImageIO.read(File(folder, "$name.png"))
    }

    private fun BufferedImage.spots(): List<Color> = listOf(Color(getRGB(60, 100)), Color(getRGB(230, 40)))

    @Test
    fun coverTheLetterAndTheSymbol() {
        open()
        await { asked.get() > 0 }
        await { rule.mainClock.advanceTimeByFrame(); look().spots().all { it == Color.RED } }
        pause(400)
        val image = look()
        assertEquals("the letter is gone", Color.RED, Color(image.getRGB(100, 100)))
        assertEquals("the symbol is gone", Color.RED, Color(image.getRGB(300, 150)))
        assertEquals("both show the same picture", 1, asked.get())
    }

    @Test
    fun theSymbolHasNoHurry() {
        works = false
        open()
        val before = look()
        assertEquals("no symbol yet", Color(before.getRGB(230, 40)), Color(before.getRGB(300, 150)))
        assertNotEquals("the letter is there at once", before.centre(), before.spots().first())
        await { asked.get() > 0 }
        pause(1_500)
        val after = look()
        assertEquals("the frame did not change", before.spots(), after.spots())
        assertNotEquals("the symbol is there", Color(after.getRGB(230, 40)), after.symbol())
    }

    @Test
    fun anotherTryWhenThePageIsPulled() {
        works = false
        open()
        await { asked.get() > 0 }
        pause(1_500)
        val without = look().spots()
        assertNotEquals(Color.RED, without[1])
        works = true
        pause(500)
        assertEquals("nobody asks on their own", 1, asked.get())
        pictures.reset()
        await { pause(16); look().spots().all { it == Color.RED } }
    }

    @Test
    fun comesBackWithoutAFlash() {
        open()
        await { rule.mainClock.advanceTimeByFrame(); look().spots().all { it == Color.RED } }
        shown = false
        pause(100)
        assertNotEquals(Color.RED, look().spots()[1])
        shown = true
        pause(16)
        val image = look()
        assertEquals(listOf(Color.RED, Color.RED), image.spots())
        assertEquals("no letter on the way", Color.RED, image.centre())
        assertEquals(1, asked.get())
    }

    @Test
    fun nobodyHearsTheLetter() {
        open()
        rule.onNode(hasText("O"), useUnmergedTree = true).assertDoesNotExist()
    }

    private fun BufferedImage.centre(): Color {

        val row = (60 until 140).map { Color(getRGB(it, 100)) }
        return row.firstOrNull { it != Color(getRGB(60, 100)) } ?: row.first()
    }

    private fun BufferedImage.symbol(): Color {
        val background = Color(getRGB(230, 40))
        return (240 until 360).map { Color(getRGB(it, 150)) }.firstOrNull { it != background } ?: background
    }
}
