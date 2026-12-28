package io.github.ricolehn.wizarr.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Test

class ContrastTest {
    private fun contrast(front: Color, back: Color): Float {
        val a = front.compositeOver(back).luminance() + 0.05f
        val b = back.luminance() + 0.05f
        return maxOf(a, b) / minOf(a, b)
    }

    private fun problems(colors: WizarrColors): List<String> = buildList {
        fun check(name: String, front: Color, back: Color, least: Float) {
            val value = contrast(front, back)
            if (value < least) add("$name %.2f".format(value))
        }
        with(colors) {
            val grounds = mapOf("canvas" to canvas, "surface" to surface, "surface2" to surface2, "surface3" to surface3)
            val texts =
                mapOf(
                    "fg" to fg,
                    "fgMuted" to fgMuted,
                    "fgSubtle" to fgSubtle,
                    "accentText" to accentText,
                    "success" to success,
                    "warning" to warning,
                    "danger" to danger,
                )
            grounds.forEach { (ground, back) ->
                texts.forEach { (text, front) ->

                    if (text != "warning" || ground != "surface3") check("$text on $ground", front, back, 4.5f)
                }
            }

            check("accentText on accentSoft", accentText, accentSoft.compositeOver(surface), 4.5f)
            check("success on successSoft", success, successSoft.compositeOver(surface), 4.5f)
            check("warning on warningSoft", warning, warningSoft.compositeOver(surface), 4.5f)
            check("danger on dangerSoft", danger, dangerSoft.compositeOver(surface), 4.5f)
            check("onAccentFill on accentFill", onAccentFill, accentFill, 4.5f)
            check("white on dangerFill", Color.White, dangerFill, 4.5f)
            check("canvas on fg", canvas, fg, 4.5f)
            check("field line", fieldLine, field, 3f)
            check("accent as a bar", accent, surface, 3f)
        }
    }

    @Test fun dark() = assertEquals(emptyList<String>(), problems(CinemaDark))

    @Test fun light() = assertEquals(emptyList<String>(), problems(CinemaLight))
}
