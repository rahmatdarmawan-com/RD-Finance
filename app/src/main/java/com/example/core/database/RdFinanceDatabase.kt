package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        WorkspaceEntity::class,
        LedgerAccountEntity::class,
        AccountEntity::class,
        CategoryEntity::class,
        JournalEntity::class,
        PostingEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        BudgetLineEntity::class,
        AuditEventEntity::class,
        BackupManifestEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RdFinanceDatabase : RoomDatabase() {
    abstract fun workspaceDao(): WorkspaceDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun auditDao(): AuditDao
    abstract fun backupManifestDao(): BackupManifestDao

    companion object {
        const val DATABASE_NAME = "rd_finance_encrypted.db"
        const val SCHEMA_VERSION = 1

        /**
         * Explicit migration registry. NO fallbackToDestructiveMigration is ever enabled
         * so user financial data cannot be silently wiped on app upgrades.
         */
        val ALL_MIGRATIONS: Array<Migration> = emptyArray()

        @Volatile
        private var sqlCipherLoaded: Boolean = false

        fun ensureSqlCipherLoaded() {
            if (!sqlCipherLoaded) {
                synchronized(this) {
                    if (!sqlCipherLoaded) {
                        System.loadLibrary("sqlcipher")
                        sqlCipherLoaded = true
                    }
                }
            }
        }

        /**
         * Builds the production encrypted Room database backed by SQLCipher AES-256.
         * Never falls back to plaintext SQLite if SQLCipher fails to initialize.
         */
        fun buildEncrypted(context: Context, databaseKey: ByteArray): RdFinanceDatabase {
            require(databaseKey.size == 32) { "Kunci SQLCipher harus 32 byte (256-bit)." }
            ensureSqlCipherLoaded()
            val factory = SupportOpenHelperFactory(databaseKey.copyOf())
            return Room.databaseBuilder(
                context.applicationContext,
                RdFinanceDatabase::class.java,
                DATABASE_NAME
            )
                .openHelperFactory(factory)
                .addMigrations(*ALL_MIGRATIONS)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
        }

        /** For local JVM/Robolectric tests verifying schema, FK integrity, and ledger math. */
        fun buildInMemoryForTests(context: Context): RdFinanceDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                RdFinanceDatabase::class.java
            )
                .allowMainThreadQueries()
                .build()
        }
    }
}
