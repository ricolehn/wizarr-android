package io.github.ricolehn.wizarr.ui.lock

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTest {
    private var time = 1_000L
    private val lock = AppLock { time }
    private val owner =
        object : LifecycleOwner {
            override val lifecycle: Lifecycle
                get() = error("Not needed")
        }

    @Test
    fun `a new process is locked`() = assertTrue(lock.closed)

    @Test
    fun `a short look at another app keeps it open`() {
        lock.open()
        lock.onStop(owner)
        time += AppLock.GRACE.toMillis()
        lock.onStart(owner)
        assertFalse(lock.closed)
    }

    @Test
    fun `it locks after a while in the background`() {
        lock.open()
        lock.onStop(owner)
        time += AppLock.GRACE.toMillis() + 1
        lock.onStart(owner)
        assertTrue(lock.closed)
    }

    @Test
    fun `coming back without having left changes nothing`() {
        lock.open()
        time += 10 * AppLock.GRACE.toMillis()
        lock.onStart(owner)
        assertFalse(lock.closed)
    }
}
