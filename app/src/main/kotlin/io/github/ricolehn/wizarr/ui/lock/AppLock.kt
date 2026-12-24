package io.github.ricolehn.wizarr.ui.lock

import android.app.KeyguardManager
import android.content.Context
import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import java.time.Duration

@Stable
class AppLock(private val elapsed: () -> Long = SystemClock::elapsedRealtime) : DefaultLifecycleObserver {
    var closed by mutableStateOf(true)
        private set

    private var left: Long? = null

    fun open() {
        closed = false
    }

    override fun onStop(owner: LifecycleOwner) {
        left = elapsed()
    }

    override fun onStart(owner: LifecycleOwner) {
        left?.let { if (elapsed() - it > GRACE.toMillis()) closed = true }
        left = null
    }

    companion object {

        val GRACE: Duration = Duration.ofMinutes(1)

        fun available(context: Context): Boolean =
            context.getSystemService(KeyguardManager::class.java).isDeviceSecure ||
                BiometricManager.from(context).canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS
    }
}
