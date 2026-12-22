package io.github.ricolehn.wizarr.data.store

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface SecretBox {

    fun seal(plain: String): String

    fun open(sealed: String): String?

    fun forget()
}

class KeystoreSecretBox(private val alias: String = "wizarr.connection") : SecretBox {
    override fun seal(plain: String): String =
        try {
            encrypt(plain)
        } catch (_: GeneralSecurityException) {

            forget()
            encrypt(plain)
        }

    private fun encrypt(plain: String): String = keystore {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val body = cipher.doFinal(plain.encodeToByteArray())
        Base64.encodeToString(cipher.iv + body, Base64.NO_WRAP)
    }

    override fun open(sealed: String): String? =
        try {
            keystore {
                val bytes = Base64.decode(sealed, Base64.NO_WRAP)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
                cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString()
            }
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    override fun forget() {
        try {
            keystore { store().deleteEntry(alias) }
        } catch (_: GeneralSecurityException) {

        } catch (_: IOException) {

        }
    }

    private fun <T> keystore(work: () -> T): T =
        try {
            work()
        } catch (error: ProviderException) {
            throw GeneralSecurityException(error)
        }

    private fun store() = KeyStore.getInstance(PROVIDER).apply { load(null) }

    private fun key(): SecretKey {
        (store().getKey(alias, null) as? SecretKey)?.let { return it }
        val spec =
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).run {
            init(spec)
            generateKey()
        }
    }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
