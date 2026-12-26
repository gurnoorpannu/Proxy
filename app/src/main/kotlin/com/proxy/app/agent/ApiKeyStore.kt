package com.proxy.app.agent

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import com.proxy.app.BuildConfig
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The user's Sarvam key, encrypted with a key that never leaves this phone's Android Keystore. */
class ApiKeyStore(context: Context) {
    private val preferences = context.getSharedPreferences("sarvam", Context.MODE_PRIVATE)

    /** The saved key, or else the one a debug build carries. Empty when there is none. */
    fun read(): String = saved() ?: BuildConfig.SARVAM_API_KEY

    fun save(apiKey: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, secret()) }
        val sealed = cipher.iv + cipher.doFinal(apiKey.toByteArray())
        preferences.edit { putString(NAME, Base64.encodeToString(sealed, Base64.NO_WRAP)) }
    }

    private fun saved(): String? {
        val sealed = Base64.decode(preferences.getString(NAME, null) ?: return null, Base64.NO_WRAP)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
            String(cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES))
        } catch (_: GeneralSecurityException) {
            null // Android can drop its keys, for example after a restore. The user enters the Sarvam key again.
        }
    }

    private fun secret(): SecretKey {
        val keys = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (keys.getKey(NAME, null) as? SecretKey)?.let { return it }
        val use = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).run {
            init(
                KeyGenParameterSpec.Builder(NAME, use)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
            generateKey()
        }
    }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val NAME = "sarvam_api_key"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
