package com.example.core.security

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cross-device encrypted backup envelope (.rdfbackup) using:
 * - Magic header: "RDFBK1" (6 bytes)
 * - Format version: 1 byte
 * - KDF iterations: 4 bytes big-endian (recorded for future migrations)
 * - Random salt: 16 bytes
 * - Random GCM IV: 12 bytes
 * - Ciphertext + 128-bit GCM authentication tag
 *
 * Uses passphrase-derived key via PBKDF2WithHmacSHA256 so backups remain restorable
 * on a new device or after reinstalling the app. Never depends on device Keystore.
 */
object BackupCrypto {
    private val MAGIC = "RDFBK1".toByteArray(Charsets.US_ASCII)
    const val FORMAT_VERSION: Byte = 1
    const val DEFAULT_PBKDF2_ITERATIONS = 210_000
    const val MIN_PASSPHRASE_LENGTH = 8
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val HEADER_SIZE = 6 + 1 + 4 + SALT_BYTES + IV_BYTES

    data class KdfMetadata(
        val algorithm: String = "PBKDF2WithHmacSHA256",
        val iterations: Int = DEFAULT_PBKDF2_ITERATIONS,
        val cipher: String = "AES/GCM/NoPadding"
    )

    fun encrypt(
        plainBytes: ByteArray,
        passphrase: String,
        iterations: Int = DEFAULT_PBKDF2_ITERATIONS
    ): ByteArray {
        require(passphrase.length >= MIN_PASSPHRASE_LENGTH) {
            "Frasa sandi minimal $MIN_PASSPHRASE_LENGTH karakter."
        }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)

        val keyBytes = deriveKey(passphrase.toCharArray(), salt, iterations)
        val secretKey = SecretKeySpec(keyBytes, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))

        val header = ByteBuffer.allocate(HEADER_SIZE).apply {
            put(MAGIC)
            put(FORMAT_VERSION)
            putInt(iterations)
            put(salt)
            put(iv)
        }.array()

        // Authenticate the unencrypted header as AAD so tampering with version/iterations fails cleanly.
        cipher.updateAAD(header)
        val ciphertext = cipher.doFinal(plainBytes)
        keyBytes.fill(0)

        return ByteArray(header.size + ciphertext.size).also { out ->
            System.arraycopy(header, 0, out, 0, header.size)
            System.arraycopy(ciphertext, 0, out, header.size, ciphertext.size)
        }
    }

    fun decrypt(envelope: ByteArray, passphrase: String): ByteArray {
        require(envelope.size > HEADER_SIZE + 16) {
            "File backup tidak valid atau terpotong."
        }
        val buffer = ByteBuffer.wrap(envelope)
        val magic = ByteArray(MAGIC.size).also { buffer.get(it) }
        require(magic.contentEquals(MAGIC)) {
            "Format file bukan backup RD Finance (.rdfbackup)."
        }
        val version = buffer.get()
        require(version == FORMAT_VERSION) {
            "Versi format backup ($version) belum didukung."
        }
        val iterations = buffer.int
        require(iterations in 10_000..2_000_000) {
            "Parameter KDF pada file backup tidak aman atau rusak."
        }
        val salt = ByteArray(SALT_BYTES).also { buffer.get(it) }
        val iv = ByteArray(IV_BYTES).also { buffer.get(it) }
        val header = envelope.copyOfRange(0, HEADER_SIZE)
        val ciphertext = envelope.copyOfRange(HEADER_SIZE, envelope.size)

        val keyBytes = deriveKey(passphrase.toCharArray(), salt, iterations)
        return try {
            val secretKey = SecretKeySpec(keyBytes, "AES")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(header)
            cipher.doFinal(ciphertext)
        } finally {
            keyBytes.fill(0)
        }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(passphrase, salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

/**
 * PBKDF2-SHA256 PIN hashing with random salt and constant-time comparison for App Lock fallback PIN.
 */
object PinHasher {
    private const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256

    data class HashedPin(val hashBase64: String, val saltBase64: String)

    fun hashPin(pin: String): HashedPin {
        require(pin.length == 6 && pin.all { it.isDigit() }) { "PIN harus terdiri dari 6 angka." }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(pin.toCharArray(), salt)
        return HashedPin(
            hashBase64 = encodeBase64(hash),
            saltBase64 = encodeBase64(salt)
        )
    }

    fun verifyPin(pin: String, storedHashBase64: String, storedSaltBase64: String): Boolean {
        if (pin.length != 6 || !pin.all { it.isDigit() }) return false
        return try {
            val expected = decodeBase64(storedHashBase64)
            val salt = decodeBase64(storedSaltBase64)
            val actual = pbkdf2(pin.toCharArray(), salt)
            val matches = MessageDigest.isEqual(expected, actual)
            actual.fill(0)
            matches
        } catch (_: Exception) {
            false
        }
    }

    private fun pbkdf2(pin: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin, salt, ITERATIONS, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    // Use java.util.Base64 on API 26+ fallback to android.util.Base64? Avoid android.util dependency
    // in pure JVM unit tests by implementing tiny pure-Kotlin Base64 or safe wrapper.
    private fun encodeBase64(bytes: ByteArray): String {
        return try {
            Base64.getEncoder().encodeToString(bytes)
        } catch (_: Throwable) {
            android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        }
    }

    private fun decodeBase64(value: String): ByteArray {
        return try {
            Base64.getDecoder().decode(value)
        } catch (_: Throwable) {
            android.util.Base64.decode(value, android.util.Base64.NO_WRAP)
        }
    }
}
