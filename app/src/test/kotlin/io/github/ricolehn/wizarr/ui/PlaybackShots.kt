package io.github.ricolehn.wizarr.ui

import io.github.ricolehn.wizarr.data.model.PlayMethod
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.robolectric.annotation.Config

@Config(qualifiers = "w360dp-h780dp-xxhdpi")
class PlaybackShots : AppStage() {
    private fun play(method: PlayMethod) = Route.Play(runBlocking { backend.history(7) }.first { it.method == method })

    @Test fun film() { open { open(Route.Playing("demo-0")) }; rule.shoot("playing-film") }

    @Test fun filmLight() { open(dark = false) { open(Route.Playing("demo-0")) }; rule.shoot("playing-film-light") }

    @Test fun episode() { open { open(Route.Playing("demo-3")) }; rule.shoot("playing-episode") }

    @Test fun paused() { open(dark = false) { open(Route.Playing("demo-2")) }; rule.shoot("playing-paused") }

    @Test fun gone() { open { open(Route.Playing("demo-9")) }; rule.shoot("playing-gone") }

    @Config(qualifiers = "w360dp-h1300dp-xhdpi")
    @Test fun whole() { open { open(Route.Playing("demo-3")) }; rule.shoot("playing-whole") }

    @Test fun over() { open { jump(Tab.Activity, play(PlayMethod.Direct)) }; rule.shoot("play") }

    @Config(qualifiers = "w360dp-h1300dp-xhdpi")
    @Test fun overWhole() { open(dark = false) { jump(Tab.Activity, play(PlayMethod.Transcode)) }; rule.shoot("play-whole") }

    @Config(qualifiers = TABLET)
    @Test fun tablet() { open { open(Route.Playing("demo-0")) }; rule.shoot("playing-tablet") }
}
