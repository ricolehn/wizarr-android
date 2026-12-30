package io.github.ricolehn.wizarr.ui

import io.github.ricolehn.wizarr.ui.playback.codec
import io.github.ricolehn.wizarr.ui.playback.container
import io.github.ricolehn.wizarr.ui.playback.quality
import io.github.ricolehn.wizarr.ui.playback.speed
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackNamesTest {
    @Test
    fun codecs() {
        assertEquals(listOf("H.264", "HEVC", "HEVC", "AV1", "MPEG-2"), listOf("h264", "hevc", "h265", "av1", "mpeg2video").map(::codec))
        assertEquals(listOf("AAC", "E-AC-3", "DTS", "TrueHD"), listOf("aac", "eac3", "dca", "truehd").map(::codec))
        assertEquals("English AAC Stereo", codec("English AAC Stereo"))
    }

    @Test
    fun containers() {
        assertEquals(listOf("MP4", "MKV", "MKV", "TS", "TS"), listOf("mov,mp4,m4a,3gp,3g2,mj2", "mkv", "matroska,webm", "ts", "mpegts").map(::container))
    }

    @Test
    fun qualities() {
        assertEquals(listOf("1080p", "4K", "SD", "1080p HEVC SDR"), listOf("1080", "4k", "sd", "1080p HEVC SDR").map(::quality))
    }

    @Test
    fun speeds() {
        assertEquals(listOf("92.4×", "1×", "1,200.5×", "fast"), listOf("92.4x", "1.0x", "1200.5x", "fast").map { speed(it, Locale.US) })
        assertEquals("8,2×", speed("8.2x", Locale.GERMANY))
    }
}
