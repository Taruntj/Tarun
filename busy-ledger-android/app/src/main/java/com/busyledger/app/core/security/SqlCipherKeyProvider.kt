package com.busyledger.app.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Generates a 256-bit random SQLCipher passphrase once and wraps it with Android Keystore
 * hardware-backed AES-GCM so the database key never exists in plaintext on disk.
 */
@Singleton
class SqlCipherKeyProvider @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences("busy_db_keystore_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEYSTORE_ALIAS = "BusyLedgerDbMasterKey"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    }

    fun getOrCreateDbPassphrase(): ByteArray {
        val wrapped = prefs.getString("wrapped_db_key", null)
        val ivStr = prefs.getString("wrapped_db_iv", null)

        return if (wrapped != null && ivStr != null) {
            unwrapKey(
                Base64.decode(wrapped, Base64.NO_WRAP),
                Base64.decode(ivStr, Base64.NO_WRAP)
            )
        } else {
            val rawKey = ByteArray(32).also { SecureRandom().nextBytes(it) }
            val (cipherBytes, iv) = wrapKey(rawKey)
            prefs.edit()
                .putString("wrapped_db_key", Base64.encodeToString(cipherBytes, Base64.NO_WRAP))
                .putString("wrapped_db_iv", Base64.encodeToString(iv, Base64.NO_WRAP))
                .apply()
            rawKey
        }
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey)?.let { return it }

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun wrapKey(rawKey: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        return cipher.doFinal(rawKey) to cipher.iv
    }

    private fun unwrapKey(wrapped: ByteArray, iv: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(wrapped)
    }
}
