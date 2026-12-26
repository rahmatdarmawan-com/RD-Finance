package com.example.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

sealed class KeyProvisionResult {
    data class Success(val databaseKey: ByteArray) : KeyProvisionResult() {
        override fun equals(other: Any?): Boolean =
            this === other || (other is Success && databaseKey.contentEquals(other.databaseKey))

        override fun hashCode(): Int = databaseKey.contentHashCode()
    }

    data class Failure(val reason: String, val cause: Throwable? = null) : KeyProvisionResult()
}

/**
 * Protects the random 256-bit SQLCipher database key using Android Keystore (AES/GCM/NoPadding).
 * Stores only the wrapped ciphertext + IV in app-private noBackupFilesDir so it never enters
 * Android Auto Backup. Fails closed if the keystore key cannot be accessed or unwrapped.
 */
class KeystoreKeyManager(private val context: Context) {

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val MASTER_KEY_ALIAS = "rd_finance_db_master_key_v1"
        private const val WRAPPED_KEY_FILENAME = "rd_db_key_v1.bin"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val IV_LENGTH_BYTES = 12
        private const val DB_KEY_LENGTH_BYTES = 32
    }

    private val wrappedKeyFile: File
        get() = File(context.noBackupFilesDir, WRAPPED_KEY_FILENAME)

    private val dbFile: File
        get() = context.getDatabasePath("rd_finance_encrypted.db")

    fun getOrCreateDatabaseKey(): KeyProvisionResult {
        return try {
            val masterKey = getOrCreateMasterKey()
            val file = wrappedKeyFile
            if (file.exists() && file.length() > IV_LENGTH_BYTES) {
                unwrapKey(masterKey, file.readBytes())
            } else {
                // Fail closed if an encrypted DB already exists but its key file is missing.
                if (dbFile.exists() && dbFile.length() > 0L) {
                    return KeyProvisionResult.Failure(
                        "File kunci database hilang sementara database terenkripsi masih ada. " +
                            "Pulihkan dari backup .rdfbackup atau reset data lokal secara eksplisit."
                    )
                }
                val newKey = ByteArray(DB_KEY_LENGTH_BYTES)
                SecureRandom().nextBytes(newKey)
                val wrapped = wrapKey(masterKey, newKey)
                val tempFile = File(context.noBackupFilesDir, "$WRAPPED_KEY_FILENAME.tmp")
                tempFile.writeBytes(wrapped)
                if (!tempFile.renameTo(file)) {
                    file.writeBytes(wrapped)
                    tempFile.delete()
                }
                KeyProvisionResult.Success(newKey)
            }
        } catch (e: Exception) {
            KeyProvisionResult.Failure(
                reason = "Gagal mengakses Android Keystore untuk membuka kunci SQLCipher (${e.javaClass.simpleName}).",
                cause = e
            )
        }
    }

    /** Encrypts a local-only safety snapshot using the Android Keystore master key (never predictable passphrases). */
    fun encryptLocalSnapshot(plainBytes: ByteArray): ByteArray {
        val masterKey = getOrCreateMasterKey()
        return wrapKey(masterKey, plainBytes)
    }

    /** Decrypts a local-only snapshot previously encrypted with [encryptLocalSnapshot]. */
    fun decryptLocalSnapshot(encryptedBytes: ByteArray): ByteArray? {
        return runCatching {
            val masterKey = getOrCreateMasterKey()
            when (val res = unwrapKey(masterKey, encryptedBytes)) {
                is KeyProvisionResult.Success -> res.databaseKey
                is KeyProvisionResult.Failure -> null
            }
        }.getOrNull()
    }

    /** Removes the wrapped key file only during explicit user-confirmed local data wipe. */
    fun resetWrappedKey() {
        runCatching {
            if (wrappedKeyFile.exists()) wrappedKeyFile.delete()
        }
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun wrapKey(masterKey: SecretKey, rawKey: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val iv = cipher.iv
        require(iv.size == IV_LENGTH_BYTES) { "IV length mismatch" }
        val encrypted = cipher.doFinal(rawKey)
        return ByteArray(iv.size + encrypted.size).also { out ->
            System.arraycopy(iv, 0, out, 0, iv.size)
            System.arraycopy(encrypted, 0, out, iv.size, encrypted.size)
        }
    }

    private fun unwrapKey(masterKey: SecretKey, payload: ByteArray): KeyProvisionResult {
        if (payload.size <= IV_LENGTH_BYTES + 16) {
            return KeyProvisionResult.Failure("Format kunci terenkripsi tidak valid atau rusak.")
        }
        val iv = payload.copyOfRange(0, IV_LENGTH_BYTES)
        val ciphertext = payload.copyOfRange(IV_LENGTH_BYTES, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val rawKey = cipher.doFinal(ciphertext)
        return KeyProvisionResult.Success(rawKey)
    }
}
