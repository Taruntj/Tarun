package com.busyledger.app.core.security

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Zero-Knowledge AES-256-GCM Backup Encryption Engine.
 * File format (.enc):
 * [4 bytes MAGIC "BLBK"] [1 byte VERSION=1] [16 bytes SALT] [12 bytes IV] [32 bytes PLAINTEXT_SHA256] [CIPHERTEXT + 16B GCM TAG]
 */
@Singleton
class CryptoBackupEngine @Inject constructor() {

    companion object {
        private val MAGIC = byteArrayOf('B'.code.toByte(), 'L'.code.toByte(), 'B'.code.toByte(), 'K'.code.toByte())
        private const val VERSION: Byte = 1
        private const val SALT_LEN = 16
        private const val IV_LEN = 12
        private const val SHA_LEN = 32
        private const val PBKDF2_ITERATIONS = 310_000
        private const val KEY_BITS = 256
        private const val GCM_TAG_BITS = 128
    }

    fun encryptBundle(plaintextZipBytes: ByteArray, passphrase: String): ByteArray {
        require(passphrase.length >= 6) { "Backup passphrase must be at least 6 characters" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { random.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { random.nextBytes(it) }
        val sha256 = sha256(plaintextZipBytes)

        val secretKey = deriveAesKey(passphrase.toCharArray(), salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintextZipBytes)

        return ByteArrayOutputStream().apply {
            write(MAGIC)
            write(VERSION.toInt())
            write(salt)
            write(iv)
            write(sha256)
            write(ciphertext)
        }.toByteArray()
    }

    fun decryptAndVerifyBundle(encryptedBytes: ByteArray, passphrase: String): ByteArray {
        val headerSize = MAGIC.size + 1 + SALT_LEN + IV_LEN + SHA_LEN
        require(encryptedBytes.size > headerSize) { "Corrupted or invalid backup file" }

        val buffer = ByteBuffer.wrap(encryptedBytes)
        val magic = ByteArray(MAGIC.size).also { buffer.get(it) }
        require(magic.contentEquals(MAGIC)) { "Not a valid BusyLedger encrypted backup (.enc)" }

        val version = buffer.get()
        require(version == VERSION) { "Unsupported backup version: $version" }

        val salt = ByteArray(SALT_LEN).also { buffer.get(it) }
        val iv = ByteArray(IV_LEN).also { buffer.get(it) }
        val expectedSha = ByteArray(SHA_LEN).also { buffer.get(it) }
        val ciphertext = ByteArray(buffer.remaining()).also { buffer.get(it) }

        val secretKey = deriveAesKey(passphrase.toCharArray(), salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plaintext = cipher.doFinal(ciphertext)

        val actualSha = sha256(plaintext)
        require(actualSha.contentEquals(expectedSha)) { "Backup integrity check (SHA-256) failed" }
        return plaintext
    }

    fun sha256Hex(bytes: ByteArray): String =
        sha256(bytes).joinToString("") { "%02x".format(it) }

    private fun sha256(bytes: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(bytes)

    private fun deriveAesKey(passphrase: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase, salt, PBKDF2_ITERATIONS, KEY_BITS)
        val keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }
}
