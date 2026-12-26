package com.example

import android.app.Application
import com.example.core.database.RdFinanceDatabase
import com.example.core.database.UserPreferencesDataStore
import com.example.core.domain.RdFinanceRepository
import com.example.core.export.LocalBackupManager
import com.example.core.network.DisabledDriveBackupGateway
import com.example.core.network.DisabledGeminiAssistantGateway
import com.example.core.network.DriveBackupGateway
import com.example.core.network.GeminiAssistantGateway
import com.example.core.security.KeyProvisionResult
import com.example.core.security.KeystoreKeyManager
import com.example.core.security.initializeReleaseFirebaseAndAppCheck

sealed class DatabaseInitState {
    data class Ready(
        val database: RdFinanceDatabase,
        val repository: RdFinanceRepository,
        val backupManager: LocalBackupManager
    ) : DatabaseInitState()

    data class BlockedEncryptionFailure(val reason: String) : DatabaseInitState()
}

class RdFinanceApplication : Application() {
    lateinit var preferencesDataStore: UserPreferencesDataStore
        private set
    lateinit var keyManager: KeystoreKeyManager
        private set
    lateinit var dbInitState: DatabaseInitState
        private set

    // Interface-only offline stubs for future optional integrations (zero network calls in M0/M1)
    val driveBackupGateway: DriveBackupGateway = DisabledDriveBackupGateway()
    val geminiAssistantGateway: GeminiAssistantGateway = DisabledGeminiAssistantGateway()

    override fun onCreate() {
        super.onCreate()
        preferencesDataStore = UserPreferencesDataStore(this)
        keyManager = KeystoreKeyManager(this)
        initializeDatabase()
        // Idempotent FirebaseApp init (and production RecaptchaAppCheckProviderFactory in release builds).
        // Failures never block offline SQLCipher financial features.
        initializeReleaseFirebaseAndAppCheck(this)
    }

    fun initializeDatabase() {
        dbInitState = try {
            when (val keyResult = keyManager.getOrCreateDatabaseKey()) {
                is KeyProvisionResult.Success -> {
                    val db = RdFinanceDatabase.buildEncrypted(this, keyResult.databaseKey)
                    keyResult.databaseKey.fill(0)
                    DatabaseInitState.Ready(
                        database = db,
                        repository = RdFinanceRepository(db),
                        backupManager = LocalBackupManager(db)
                    )
                }
                is KeyProvisionResult.Failure -> {
                    DatabaseInitState.BlockedEncryptionFailure(keyResult.reason)
                }
            }
        } catch (e: Throwable) {
            DatabaseInitState.BlockedEncryptionFailure(
                "SQLCipher tidak dapat diinisialisasi (${e.javaClass.simpleName}: ${e.message ?: "kesalahan native"})."
            )
        }
    }
}
