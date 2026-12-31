package io.github.ricolehn.wizarr.ui

import android.graphics.Rect
import io.github.ricolehn.wizarr.data.model.InviteStatus
import io.github.ricolehn.wizarr.ui.app.Navigator
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

@Config(qualifiers = SCROLL)
class ComingBackTest : AppStage() {
    private fun picture(name: String): BufferedImage {
        rule.shoot("back/$name")
        return ImageIO.read(File(folder, "back/$name.png"))
    }

    private fun BufferedImage.difference(other: BufferedImage): Rect? {
        val found = Rect(width, height, 0, 0)
        val mine = getRGB(0, 0, width, height, null, 0, width)
        val theirs = other.getRGB(0, 0, width, height, null, 0, width)
        for (index in mine.indices) {
            val far = (0..16 step 8).any { abs((mine[index] shr it and 255) - (theirs[index] shr it and 255)) > SLIGHT }
            if (!far) continue
            val x = index % width
            val y = index / width
            found.set(minOf(found.left, x), minOf(found.top, y), maxOf(found.right, x + 1), maxOf(found.bottom, y + 1))
        }
        return found.takeUnless { it.isEmpty }
    }

    private fun stays(name: String, place: Navigator.() -> Unit, away: Navigator.() -> Unit, back: Navigator.() -> Unit) {
        open(place = place)
        settle(3_000)
        go(away)
        settle()
        go(back)

        settle(CHANGE)
        val early = picture("$name-early")
        settle(3_000)
        val late = picture("$name-late")
        val difference = early.difference(late)
        if (difference == null) File(folder, "back").listFiles { file -> file.name.startsWith("$name-") }?.forEach { it.delete() }
        assertNull("still moving", difference)
    }

    @Test fun activityFromTheHistory() = stays("activity", { select(Tab.Activity) }, { open(Route.History()) }, { back() })

    @Test fun activityFromAnotherTab() = stays("activity-tab", { select(Tab.Activity) }, { select(Tab.People) }, { select(Tab.Activity) })

    @Test fun historyFromAPlay() = stays("history", { jump(Tab.Activity, Route.History()) }, { open(latestPlay) }, { back() })

    @Test fun play() = stays("play", { jump(Tab.Activity, latestPlay) }, { open(Route.Person("account:14")) }, { back() })

    @Test fun people() = stays("people", { select(Tab.People) }, { open(Route.Person("account:14")) }, { back() })

    @Test
    fun person() =
        stays("person", { jump(Tab.People, Route.Person("account:14")) }, { open(Route.History("ben")) }, { back() })

    @Test fun invites() = stays("invites", { select(Tab.Invites) }, { select(Tab.Home) }, { select(Tab.Invites) })

    @Test
    fun usedInvite() {
        val used = Route.Invite(runBlocking { backend.invites() }.first { it.status == InviteStatus.Used }.id)
        stays("used-invite", { jump(Tab.Invites, used) }, { select(Tab.Home) }, { select(Tab.Invites) })
    }

    @Test fun servers() = stays("servers", { open(Route.Settings); open(Route.Servers) }, { open(Route.Server(1)) }, { back() })

    @Test fun settings() = stays("settings", { open(Route.Settings) }, { open(Route.About) }, { back() })

    @Test fun about() = stays("about", { open(Route.Settings); open(Route.About) }, { open(Route.Licences) }, { back() })

    @Test
    fun theFirstTimeThereIsAnEntrance() {
        open()
        go { select(Tab.Activity) }
        settle(CHANGE)
        val early = picture("entrance-early")
        settle(3_000)
        val late = picture("entrance-late")
        assertTrue("the bars are still growing", (early.difference(late)?.height() ?: 0) > 200)
    }

    private companion object {

        const val CHANGE = 520L

        const val SLIGHT = 10
    }
}
