package io.github.ricolehn.wizarr.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.ServerType
import io.github.ricolehn.wizarr.ui.components.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xhdpi", application = android.app.Application::class)
class GalleryTest {
    @get:Rule val rule = createComposeRule()

    @Before fun images() = eagerImages()

    @Composable
    private fun Gallery(phase: Phase, count: Int) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                WizarrLogo(48.dp)
                Avatar("olivia", size = 48.dp)
                Avatar("noah", size = 48.dp, ring = 0.2f, tone = Tone.Warning)
                Avatar("hugo", size = 88.dp, ring = 0.75f)
                Avatar("Jonas", size = 48.dp, ring = 0f, faded = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ServerType.entries.take(9).forEach { ServerTile(it, size = 36.dp) }
            }
            SectionHeader("Needs you", count = count, countTone = Tone.Warning)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tone.entries.forEach { StatusPill(it.name, it) }
            }
            WizarrButton("Create invite", {}, size = ButtonSize.Large, icon = R.drawable.ic_add, phase = phase)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WizarrButton("Primary", {})
                WizarrButton("Second", {}, kind = ButtonKind.Secondary)
                WizarrButton("Quiet", {}, kind = ButtonKind.Quiet)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WizarrButton("Delete", {}, kind = ButtonKind.Danger, size = ButtonSize.Small)
                WizarrButton("Disabled", {}, enabled = false, size = ButtonSize.Small)
                GlyphButton(R.drawable.ic_settings, "Settings", {})
                GlyphButton(R.drawable.ic_share, "Share", {}, filled = true)
            }
            CinemaCard { BoneRow(); BoneRow() }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Poster("file:///android_asset/demo/lighthouse.webp", Modifier.size(80.dp, 120.dp))
                Poster("file:///android_asset/demo/nothing.webp", Modifier.size(80.dp, 120.dp))
                Box(Modifier.background(Color.White).padding(12.dp)) { QrCode("https://wizarr.example.com/j/CINEMA", Modifier.size(96.dp)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FillingGlyph(R.drawable.ic_home, R.drawable.ic_home_filled, true, null)
                FillingGlyph(R.drawable.ic_group, R.drawable.ic_group_filled, false, null)
                RollingNumber(count * 137)
            }
        }
    }

    @Test
    fun dark() {
        rule.setContent { Stage { Gallery(Phase.Idle, 4) } }
        rule.shoot("gallery-dark")
    }

    @Test
    fun light() {
        rule.setContent { Stage(dark = false) { Gallery(Phase.Idle, 4) } }
        rule.shoot("gallery-light")
    }

    @Test
    fun moving() {
        var phase by mutableStateOf(Phase.Idle)
        var count by mutableIntStateOf(4)
        rule.mainClock.autoAdvance = false
        rule.setContent { Stage { Gallery(phase, count) } }
        rule.mainClock.advanceTimeBy(1000)
        phase = Phase.Working
        count = 9
        rule.film("gallery-moving", 8, 48)
    }
}
