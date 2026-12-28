package io.github.ricolehn.wizarr.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Insets as AndroidInsets
import android.view.WindowInsets
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.app.Navigator
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import io.github.ricolehn.wizarr.ui.components.WizarrLogo
import io.github.ricolehn.wizarr.ui.connect.PosterWall
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.io.File
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

@Config(qualifiers = StoreShots.PORTRAIT)
class StoreShots : AppStage() {
    private val german = System.getenv("WIZARR_SHOTS_LANGUAGE") == "de"
    private val folder = File("../fastlane/metadata/android/${if (german) "de-DE" else "en-US"}/images")
    private var headline: String? = null
    override val address
        get() = "https://wizarr.example.com/".toHttpUrl()

    @Before fun onlyWhenAsked() = assumeTrue(System.getenv("WIZARR_STORE") == "1")

    @Composable
    override fun Frame(app: @Composable () -> Unit) {
        val words = headline ?: return app()
        val colors = WizarrTheme.colors
        val glow = colors.accent.copy(alpha = if (colors.isDark) 0.34f else 0.22f)
        Box(
            Modifier.fillMaxSize().background(colors.canvas).drawBehind {
                drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), Offset(size.width / 2, size.height * 0.34f), size.width * 0.95f))
            }
        ) {
            Box(Modifier.fillMaxWidth().height(124.dp).padding(horizontal = 16.dp), Alignment.Center) {
                Text(
                    words,
                    color = colors.fg,
                    fontSize = 30.sp,
                    lineHeight = 35.sp,
                    letterSpacing = (-0.02).em,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
            Phone(Modifier.fillMaxWidth().wrapContentSize(Alignment.TopCenter, unbounded = true).offset(y = 128.dp), app)
        }
    }

    @Composable
    private fun Phone(modifier: Modifier, app: @Composable () -> Unit) {
        val colors = WizarrTheme.colors
        val shape = RoundedCornerShape(38.dp)
        Box(
            modifier
                .shadow(28.dp, shape)
                .background(Color(0xFF05060A), shape)
                .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
                .padding(7.dp)
                .clip(RoundedCornerShape(31.dp))
        ) {
            CompositionLocalProvider(LocalDensity provides Density(INSIDE, 1f)) {
                Box(Modifier.requiredSize(392.dp, 872.dp)) {
                    app()
                    StatusBar(if (german) "20:15" else "8:15", colors.fg)
                }
            }
        }
    }

    @Composable
    private fun StatusBar(time: String, color: Color) {
        Row(
            Modifier.fillMaxWidth().height(STATUS.dp).padding(start = 30.dp, end = 26.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            Text(time, color = color, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(17.dp, 13.dp)) {

                    val slice = Path().apply {
                        moveTo(size.width / 2, size.height)
                        lineTo(0f, size.height * 0.28f)
                        quadraticTo(size.width / 2, -size.height * 0.3f, size.width, size.height * 0.28f)
                        close()
                    }
                    drawPath(slice, color)
                }
                Canvas(Modifier.size(24.dp, 12.dp)) {
                    val body = Size(size.width - 3.dp.toPx(), size.height)
                    val line = 1.2.dp.toPx()
                    drawRoundRect(color, Offset(line / 2, line / 2), Size(body.width - line, body.height - line), CornerRadius(3.5.dp.toPx()), Stroke(line), 0.6f)
                    drawRoundRect(color, Offset(2.4.dp.toPx(), 2.4.dp.toPx()), Size((body.width - 4.8.dp.toPx()) * 0.8f, body.height - 4.8.dp.toPx()), CornerRadius(1.6.dp.toPx()))
                    drawRoundRect(color, Offset(body.width + 1.dp.toPx(), size.height * 0.33f), Size(1.8.dp.toPx(), size.height * 0.34f), CornerRadius(1.dp.toPx()), alpha = 0.6f)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(STATUS.dp), Alignment.Center) { Box(Modifier.size(12.dp).background(Color.Black, CircleShape)) }
    }

    private fun phone(name: String, english: String, inGerman: String, dark: Boolean = true, by: Float = 0f, place: Navigator.() -> Unit) {
        headline = if (german) inGerman else english
        rule.activity.window.decorView.setOnApplyWindowInsetsListener { view, _ ->
            val top = AndroidInsets.of(0, (STATUS * INSIDE).toInt(), 0, 0)
            view.onApplyWindowInsets(WindowInsets.Builder().setInsets(WindowInsets.Type.statusBars(), top).build())
        }
        open(dark = dark, place = place)
        rule.activity.window.decorView.requestApplyInsets()
        settle()
        if (by > 0f) {
            rule.onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, by) }
            settle()
        }
        save("phoneScreenshots/$name.jpg")
    }

    private fun tablet(name: String, dark: Boolean = true, place: Navigator.() -> Unit) {
        open(dark = dark, place = place)
        save("tenInchScreenshots/$name.jpg")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun save(path: String) {
        val file = folder.resolve(path)
        file.parentFile!!.mkdirs()
        val raw = File.createTempFile("store", ".png")
        rule.onRoot().captureRoboImage(raw, always)
        val picture = BitmapFactory.decodeFile(raw.path)
        raw.delete()
        picture.setHasAlpha(false)
        file.outputStream().use { picture.compress(if (path.endsWith("png")) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 93, it) }
    }

    @Test fun phoneHome() = phone("1", "See what needs you", "Sieh, was auf\ndich wartet") { select(Tab.Home) }

    @Test fun phoneTicket() = phone("2", "Invites that look\nlike tickets", "Einladungen, die wie\nTickets aussehen") { jump(Tab.Invites, Route.Invite(2)) }

    @Test fun phoneNewInvite() = phone("3", "Somebody new\nin a few taps", "In wenigen Schritten\njemanden einladen") { jump(Tab.Invites, Route.NewInvite()) }

    @Test fun phonePeople() = phone("4", "Everybody on all\nyour servers", "Alle Personen auf\nallen Servern") { jump(Tab.People) }

    @Test fun phonePerson() = phone("5", "Access in days,\nat a glance", "Zugang in Tagen,\nauf einen Blick", dark = false) { jump(Tab.People, Route.Person("lena@example.com")) }

    @Test fun phoneActivity() = phone("6", "What people\nwatch most", "Was am meisten\ngeschaut wird", by = 1_290f) { jump(Tab.Activity) }

    @Test fun phoneServers() = phone("7", "Notice when\na server is down", "Erfahre, wenn ein\nServer ausfällt") { open(Route.Servers) }

    @Test fun phoneLight() = phone("8", "Light, dark or\nin your colours", "Hell, dunkel oder\nin deinen Farben", dark = false) { jump(Tab.Invites) }

    @Test @Config(qualifiers = LANDSCAPE) fun tabletHome() = tablet("1") { select(Tab.Home) }

    @Test @Config(qualifiers = LANDSCAPE) fun tabletPeople() = tablet("2") { jump(Tab.People, Route.Person("lena@example.com")) }

    @Test @Config(qualifiers = LANDSCAPE) fun tabletInvites() = tablet("3", dark = false) { jump(Tab.Invites, Route.Invite(2)) }

    @Test @Config(qualifiers = LANDSCAPE) fun tabletActivity() = tablet("4") { jump(Tab.Activity) }

    @Test
    @Config(qualifiers = "w256dp-h256dp-xhdpi")
    fun icon() {

        rule.setContent {
            Box(Modifier.fillMaxSize().background(colorResource(R.color.logo_red)), Alignment.Center) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(384.dp))
            }
        }
        save("icon.png")
    }

    @Test
    @Config(qualifiers = "w512dp-h250dp-land-xhdpi")
    fun feature() {
        val posters = File("src/main/assets/demo").listFiles { it.isFile }.orEmpty().map { it.name }.sorted().map { "file:///android_asset/demo/$it" }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Stage {
                val canvas = WizarrTheme.colors.canvas
                Box(Modifier.fillMaxSize()) {
                    PosterWall(
                        posters,
                        Modifier.fillMaxSize().drawWithContent {
                            drawContent()
                            drawRect(Brush.horizontalGradient(0f to canvas, 0.42f to canvas.copy(alpha = 0.93f), 0.8f to canvas.copy(alpha = 0.12f), 1f to Color.Transparent))
                        },
                        poster = 84.dp,
                    )
                    Column(Modifier.align(Alignment.CenterStart).padding(start = 36.dp).width(250.dp), Arrangement.spacedBy(14.dp)) {
                        WizarrLogo(64.dp)
                        Text(text(R.string.connect_title), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        settle(1_200)
        save("featureGraphic.png")
    }

    companion object {
        const val PORTRAIT = "w360dp-h640dp-xxhdpi"
        const val LANDSCAPE = "w1280dp-h720dp-land-xhdpi"

        private const val INSIDE = 2.22f
        private const val STATUS = 40
    }
}
