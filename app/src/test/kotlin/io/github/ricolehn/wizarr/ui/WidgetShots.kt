package io.github.ricolehn.wizarr.ui

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.ricolehn.wizarr.data.store.AppSettings
import io.github.ricolehn.wizarr.data.store.ThemeMode
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.widget.Content
import io.github.ricolehn.wizarr.widget.WidgetSnapshot
import io.github.ricolehn.wizarr.widget.WidgetTheme
import io.github.ricolehn.wizarr.widget.WizarrWidget
import java.io.File
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xhdpi", application = android.app.Application::class)
class WidgetShots {
    private val now = Instant.parse("2026-12-27T19:30:00Z")
    private val full =
        WizarrWidget.sample(now).let { sample ->
            sample.copy(
                notes =
                    listOf(WidgetSnapshot.Note(WidgetSnapshot.Kind.ServerDown, "Story Shelf", null, Route.Server(3))) +
                        sample.notes +
                        WidgetSnapshot.Note(WidgetSnapshot.Kind.InviteUnused, "Book club", now.minus(Duration.ofDays(2)).epochSecond, Route.Invite(4))
            )
        }

    private fun shoot(name: String, size: DpSize, snapshot: WidgetSnapshot?, theme: ThemeMode, names: Boolean = true) = runTest {
        speak()
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val widget =
            object : GlanceAppWidget() {
                override val sizeMode = SizeMode.Exact

                override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent {
                    WidgetTheme(AppSettings(theme = theme)) { Content(snapshot, now, names) }
                }
            }
        val density = activity.resources.displayMetrics.density
        val frame = FrameLayout(activity)
        val width = (size.width.value * density).toInt()
        val height = (size.height.value * density).toInt()
        frame.addView(widget.compose(activity, size = size).apply(activity, frame), FrameLayout.LayoutParams(width, height))
        activity.setContentView(frame, FrameLayout.LayoutParams(width, height))
        frame.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        frame.layout(0, 0, width, height)
        frame.captureRoboImage(File(folder, "widget-$name.png"), always)
    }

    @Test fun small() = shoot("small", DpSize(160.dp, 160.dp), full, ThemeMode.Dark)

    @Test fun wide() = shoot("wide", DpSize(340.dp, 160.dp), full, ThemeMode.Dark)

    @Test fun wideLight() = shoot("wide-light", DpSize(340.dp, 160.dp), full, ThemeMode.Light)

    @Test fun tall() = shoot("tall", DpSize(340.dp, 250.dp), full, ThemeMode.Light)

    @Test fun large() = shoot("large", DpSize(340.dp, 350.dp), full, ThemeMode.Dark)

    @Test fun clear() = shoot("clear", DpSize(340.dp, 250.dp), full.copy(notes = emptyList()), ThemeMode.Dark)

    @Test fun locked() = shoot("locked", DpSize(340.dp, 250.dp), full, ThemeMode.Dark, names = false)

    @Test fun welcome() = shoot("welcome", DpSize(340.dp, 160.dp), null, ThemeMode.Dark)
}
