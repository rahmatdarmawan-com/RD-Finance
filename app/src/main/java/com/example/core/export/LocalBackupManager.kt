package com.example.core.export

import androidx.room.withTransaction
import com.example.BuildConfig
import com.example.core.database.AccountEntity
import com.example.core.database.AuditEventEntity
import com.example.core.database.BackupManifestEntity
import com.example.core.database.BudgetEntity
import com.example.core.database.BudgetLineEntity
import com.example.core.database.CategoryEntity
import com.example.core.database.JournalEntity
import com.example.core.database.LedgerAccountEntity
import com.example.core.database.PostingEntity
import com.example.core.database.RdFinanceDatabase
import com.example.core.database.TransactionEntity
import com.example.core.database.WorkspaceEntity
import com.example.core.domain.LedgerCalculator
import com.example.core.security.BackupCrypto
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupPreview(
    val schemaVersion: Int,
    val appVersion: String,
    val createdAtUtc: Long,
    val workspaceCount: Int,
    val accountCount: Int,
    val transactionCount: Int,
    val checksumSha256: String,
    val ledgerBalanced: Boolean,
    val rawDataJson: String
)

data class BackupCreationResult(
    val encryptedBytes: ByteArray,
    val manifest: BackupManifestEntity
)

/**
 * Handles portable encrypted local backup (.rdfbackup) creation and atomic verified restore.
 *
 * Inside encrypted payload (ZIP):
 * - manifest.json (schema_version, app_version, KDF metadata, SHA-256 checksum, counts)
 * - data.json     (consistent snapshot of every Room table read inside a single DB transaction)
 */
class LocalBackupManager(private val database: RdFinanceDatabase) {

    suspend fun createEncryptedBackup(
        passphrase: String,
        iterations: Int = BackupCrypto.DEFAULT_PBKDF2_ITERATIONS,
        destinationType: String = "LOCAL_SAF"
    ): BackupCreationResult {
        require(passphrase.length >= BackupCrypto.MIN_PASSPHRASE_LENGTH) {
            "Frasa sandi minimal ${BackupCrypto.MIN_PASSPHRASE_LENGTH} karakter."
        }
        val now = System.currentTimeMillis()
        val snapshotJson = exportAllTablesAsJson()
        val dataBytes = snapshotJson.toByteArray(Charsets.UTF_8)
        val checksum = BackupCrypto.sha256Hex(dataBytes)

        val wsCount = database.workspaceDao().getAll().size
        val accCount = database.accountDao().getAll().size
        val txCount = database.transactionDao().getAll().size

        val manifestJson = JSONObject().apply {
            put("schema_version", RdFinanceDatabase.SCHEMA_VERSION)
            put("app_version", BuildConfig.VERSION_NAME)
            put("created_at_utc", now)
            put("kdf", "PBKDF2WithHmacSHA256")
            put("iterations", iterations)
            put("cipher", "AES/GCM/NoPadding")
            put("checksum_sha256", checksum)
            put("workspace_count", wsCount)
            put("account_count", accCount)
            put("transaction_count", txCount)
        }.toString()

        val zipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(manifestJson.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("data.json"))
                zip.write(dataBytes)
                zip.closeEntry()
            }
            baos.toByteArray()
        }

        val encrypted = BackupCrypto.encrypt(zipBytes, passphrase, iterations)
        val manifest = BackupManifestEntity(
            id = UUID.randomUUID().toString(),
            createdAtUtc = now,
            schemaVersion = RdFinanceDatabase.SCHEMA_VERSION,
            checksumSha256 = checksum,
            destinationType = destinationType,
            workspaceCount = wsCount,
            transactionCount = txCount,
            status = "BERHASIL"
        )
        return BackupCreationResult(encrypted, manifest)
    }

    /** Decrypts and validates integrity, checksum, schema version, and balanced journals before restore confirmation. */
    fun decryptAndVerifyBackup(encryptedBytes: ByteArray, passphrase: String): Result<BackupPreview> {
        return runCatching {
            val zipBytes = BackupCrypto.decrypt(encryptedBytes, passphrase)
            var manifestText: String? = null
            var dataBytes: ByteArray? = null

            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val content = zis.readBytes()
                    when (entry.name) {
                        "manifest.json" -> manifestText = String(content, Charsets.UTF_8)
                        "data.json" -> dataBytes = content
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val mJson = JSONObject(manifestText ?: error("Manifest backup tidak ditemukan."))
            val rawBytes = dataBytes ?: error("Data backup tidak ditemukan.")
            val schemaVersion = mJson.getInt("schema_version")
            require(schemaVersion <= RdFinanceDatabase.SCHEMA_VERSION) {
                "Versi skema backup ($schemaVersion) lebih baru dari aplikasi ini."
            }
            val expectedChecksum = mJson.getString("checksum_sha256")
            val actualChecksum = BackupCrypto.sha256Hex(rawBytes)
            require(expectedChecksum.equals(actualChecksum, ignoreCase = true)) {
                "Checksum tidak cocok. File backup mungkin rusak atau dimodifikasi."
            }

            val rawJson = String(rawBytes, Charsets.UTF_8)
            val parsed = parseAllTables(JSONObject(rawJson))
            val isBalanced = LedgerCalculator.verifyPostingsBalanced(parsed.postings)
            require(isBalanced) {
                "Verifikasi jurnal gagal: terdapat posting tidak seimbang di dalam backup."
            }

            BackupPreview(
                schemaVersion = schemaVersion,
                appVersion = mJson.optString("app_version", "unknown"),
                createdAtUtc = mJson.optLong("created_at_utc", 0L),
                workspaceCount = parsed.workspaces.size,
                accountCount = parsed.accounts.size,
                transactionCount = parsed.transactions.size,
                checksumSha256 = actualChecksum,
                ledgerBalanced = isBalanced,
                rawDataJson = rawJson
            )
        }
    }

    /** Atomically replaces all local database tables with the verified backup payload. Rolls back on any error. */
    suspend fun restoreReplaceAtomically(preview: BackupPreview): Result<String?> {
        return runCatching {
            val parsed = parseAllTables(JSONObject(preview.rawDataJson))
            require(LedgerCalculator.verifyPostingsBalanced(parsed.postings)) {
                "Jurnal dalam backup tidak seimbang."
            }
            database.withTransaction {
                database.transactionDao().deleteAll()
                database.budgetDao().deleteAllBudgetLines()
                database.budgetDao().deleteAllBudgets()
                database.ledgerDao().deleteAllPostings()
                database.ledgerDao().deleteAllJournals()
                database.accountDao().deleteAll()
                database.categoryDao().deleteAll()
                database.ledgerDao().deleteAllLedgerAccounts()
                database.auditDao().deleteAll()
                database.backupManifestDao().deleteAll()
                database.workspaceDao().deleteAll()

                parsed.workspaces.forEach { database.workspaceDao().insert(it) }
                if (parsed.ledgerAccounts.isNotEmpty()) database.ledgerDao().insertLedgerAccounts(parsed.ledgerAccounts)
                if (parsed.accounts.isNotEmpty()) database.accountDao().insertAll(parsed.accounts)
                if (parsed.categories.isNotEmpty()) database.categoryDao().insertAll(parsed.categories)
                if (parsed.journals.isNotEmpty()) database.ledgerDao().insertJournals(parsed.journals)
                if (parsed.postings.isNotEmpty()) database.ledgerDao().insertPostings(parsed.postings)
                if (parsed.transactions.isNotEmpty()) database.transactionDao().insertAll(parsed.transactions)
                if (parsed.budgets.isNotEmpty()) database.budgetDao().insertBudgets(parsed.budgets)
                if (parsed.budgetLines.isNotEmpty()) database.budgetDao().insertBudgetLines(parsed.budgetLines)
                if (parsed.auditEvents.isNotEmpty()) database.auditDao().insertAll(parsed.auditEvents)
                database.backupManifestDao().insert(
                    BackupManifestEntity(
                        id = UUID.randomUUID().toString(),
                        createdAtUtc = System.currentTimeMillis(),
                        schemaVersion = preview.schemaVersion,
                        checksumSha256 = preview.checksumSha256,
                        destinationType = "RESTORE_LOCAL",
                        workspaceCount = parsed.workspaces.size,
                        transactionCount = parsed.transactions.size,
                        status = "DIPULIHKAN"
                    )
                )
            }
            parsed.workspaces.firstOrNull()?.id
        }
    }

    private suspend fun exportAllTablesAsJson(): String {
        return database.withTransaction {
            JSONObject().apply {
                put("workspaces", JSONArray().apply {
                    database.workspaceDao().getAll().forEach { ws ->
                        put(JSONObject().apply {
                            put("id", ws.id)
                            put("type", ws.type)
                            put("name", ws.name)
                            put("currency", ws.currency)
                            put("createdAtUtc", ws.createdAtUtc)
                            if (ws.archivedAtUtc != null) put("archivedAtUtc", ws.archivedAtUtc)
                        })
                    }
                })
                put("ledger_accounts", JSONArray().apply {
                    database.ledgerDao().getAllLedgerAccounts().forEach { l ->
                        put(JSONObject().apply {
                            put("id", l.id)
                            put("workspaceId", l.workspaceId)
                            put("code", l.code)
                            put("name", l.name)
                            put("classification", l.classification)
                            if (l.systemRole != null) put("systemRole", l.systemRole)
                        })
                    }
                })
                put("accounts", JSONArray().apply {
                    database.accountDao().getAll().forEach { a ->
                        put(JSONObject().apply {
                            put("id", a.id)
                            put("workspaceId", a.workspaceId)
                            put("name", a.name)
                            put("kind", a.kind)
                            put("currency", a.currency)
                            put("ledgerAccountId", a.ledgerAccountId)
                            put("createdAtUtc", a.createdAtUtc)
                            if (a.archivedAtUtc != null) put("archivedAtUtc", a.archivedAtUtc)
                        })
                    }
                })
                put("categories", JSONArray().apply {
                    database.categoryDao().getAll().forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("workspaceId", c.workspaceId)
                            put("name", c.name)
                            put("type", c.type)
                            put("iconKey", c.iconKey)
                            put("colorHex", c.colorHex)
                            put("ledgerAccountId", c.ledgerAccountId)
                            put("isSystem", c.isSystem)
                            if (c.archivedAtUtc != null) put("archivedAtUtc", c.archivedAtUtc)
                        })
                    }
                })
                put("journals", JSONArray().apply {
                    database.ledgerDao().getAllJournals().forEach { j ->
                        put(JSONObject().apply {
                            put("id", j.id)
                            put("workspaceId", j.workspaceId)
                            if (j.txId != null) put("txId", j.txId)
                            put("entryDateUtc", j.entryDateUtc)
                            put("description", j.description)
                            put("status", j.status)
                            if (j.reversalOfJournalId != null) put("reversalOfJournalId", j.reversalOfJournalId)
                            put("createdAtUtc", j.createdAtUtc)
                        })
                    }
                })
                put("postings", JSONArray().apply {
                    database.ledgerDao().getAllPostings().forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("journalId", p.journalId)
                            put("workspaceId", p.workspaceId)
                            put("ledgerAccountId", p.ledgerAccountId)
                            put("debitMinor", p.debitMinor)
                            put("creditMinor", p.creditMinor)
                        })
                    }
                })
                put("transactions", JSONArray().apply {
                    database.transactionDao().getAll().forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id)
                            put("workspaceId", t.workspaceId)
                            put("type", t.type)
                            put("occurredAtUtc", t.occurredAtUtc)
                            put("amountMinor", t.amountMinor)
                            put("feeMinor", t.feeMinor)
                            put("currency", t.currency)
                            put("accountId", t.accountId)
                            if (t.toAccountId != null) put("toAccountId", t.toAccountId)
                            if (t.categoryId != null) put("categoryId", t.categoryId)
                            put("journalId", t.journalId)
                            if (t.referenceTxId != null) put("referenceTxId", t.referenceTxId)
                            put("source", t.source)
                            put("note", t.note)
                            put("status", t.status)
                            put("revisionNumber", t.revisionNumber)
                            put("createdAtUtc", t.createdAtUtc)
                            put("updatedAtUtc", t.updatedAtUtc)
                        })
                    }
                })
                put("budgets", JSONArray().apply {
                    database.budgetDao().getAllBudgets().forEach { b ->
                        put(JSONObject().apply {
                            put("id", b.id)
                            put("workspaceId", b.workspaceId)
                            put("yearMonth", b.yearMonth)
                            put("version", b.version)
                            put("createdAtUtc", b.createdAtUtc)
                        })
                    }
                })
                put("budget_lines", JSONArray().apply {
                    database.budgetDao().getAllBudgetLines().forEach { bl ->
                        put(JSONObject().apply {
                            put("id", bl.id)
                            put("budgetId", bl.budgetId)
                            put("workspaceId", bl.workspaceId)
                            put("categoryId", bl.categoryId)
                            put("limitMinor", bl.limitMinor)
                        })
                    }
                })
                put("audit_events", JSONArray().apply {
                    database.auditDao().getAll().forEach { ev ->
                        put(JSONObject().apply {
                            put("id", ev.id)
                            if (ev.workspaceId != null) put("workspaceId", ev.workspaceId)
                            put("entityType", ev.entityType)
                            put("entityId", ev.entityId)
                            put("action", ev.action)
                            put("summary", ev.summary)
                            put("timestampUtc", ev.timestampUtc)
                        })
                    }
                })
            }.toString()
        }
    }

    private data class ParsedBackupData(
        val workspaces: List<WorkspaceEntity>,
        val ledgerAccounts: List<LedgerAccountEntity>,
        val accounts: List<AccountEntity>,
        val categories: List<CategoryEntity>,
        val journals: List<JournalEntity>,
        val postings: List<PostingEntity>,
        val transactions: List<TransactionEntity>,
        val budgets: List<BudgetEntity>,
        val budgetLines: List<BudgetLineEntity>,
        val auditEvents: List<AuditEventEntity>
    )

    private fun parseAllTables(root: JSONObject): ParsedBackupData {
        fun JSONArray.mapObjects(block: (JSONObject) -> Unit) {
            for (i in 0 until length()) block(getJSONObject(i))
        }

        val workspaces = mutableListOf<WorkspaceEntity>()
        root.optJSONArray("workspaces")?.mapObjects { o ->
            workspaces += WorkspaceEntity(
                id = o.getString("id"),
                type = o.getString("type"),
                name = o.getString("name"),
                currency = o.optString("currency", "IDR"),
                createdAtUtc = o.getLong("createdAtUtc"),
                archivedAtUtc = if (o.has("archivedAtUtc")) o.getLong("archivedAtUtc") else null
            )
        }

        val ledgerAccounts = mutableListOf<LedgerAccountEntity>()
        root.optJSONArray("ledger_accounts")?.mapObjects { o ->
            ledgerAccounts += LedgerAccountEntity(
                id = o.getString("id"),
                workspaceId = o.getString("workspaceId"),
                code = o.getString("code"),
                name = o.getString("name"),
                classification = o.getString("classification"),
                systemRole = if (o.has("systemRole")) o.getString("systemRole") else null
            )
        }

        val accounts = mutableListOf<AccountEntity>()
        root.optJSONArray("accounts")?.mapObjects { o ->
            accounts += AccountEntity(
                id = o.getString("id"),
                workspaceId = o.getString("workspaceId"),
                name = o.getString("name"),
                kind = o.getString("kind"),
                currency = o.optString("currency", "IDR"),
                ledgerAccountId = o.getString("ledgerAccountId"),
                createdAtUtc = o.getLong("createdAtUtc"),
                archivedAtUtc = if (o.has("archivedAtUtc")) o.getLong("archivedAtUtc") else null
            )
        }

        val categories = mutableListOf<CategoryEntity>()
        root.optJSONArray("categories")?.mapObjects { o ->
            categories += CategoryEntity(
                id = o.getString("id"),
                workspaceId = o.getString("workspaceId"),
                name = o.getString("name"),
                type = o.getString("type"),
                iconKey = o.optString("iconKey", "label"),
                colorHex = o.optString("colorHex", "#174E38"),
                ledgerAccountId = o.getString("ledgerAccountId"),
                isSystem = o.optBoolean("isSystem", false),
                archivedAtUtc = if (o.has("archivedAtUtc")) o.getLong("archivedAtUtc") else null
            )
        }

        val journals = mutableListOf<JournalEntity>()
        root.optJSONArray("journals")?.mapObjects { o ->
            journals += JournalEntity(
                id = o.getString("id"),
                workspaceId = o.getString("workspaceId"),
                txId = if (o.has("txId")) o.getString("txId") else null,
                entryDateUtc = o.getLong("entryDateUtc"),
                description = o.getString("description"),
                status = o.getString("status"),
                reversalOfJournalId = if (o.has("reversalOfJournalId")) o.getString("reversalOfJournalId") else null,
                createdAtUtc = o.getLong("createdAtUtc")
            )
        }

        val postings = mutableListOf<PostingEntity>()
        root.optJSONArray("postings")?.mapObjects { o ->
            postings += PostingEntity(
                id = o.getString("id"),
                journalId = o.getString("journalId"),
                workspaceId = o.getString("workspaceId"),
                ledgerAccountId = o.getString("ledgerAccountId"),
                debitMinor = o.getLong("debitMinor"),
                creditMinor = o.getLong("creditMinor")
            )
        }

        val transactions = mutableListOf<TransactionEntity>()
        root.optJSONArray("transactions")?.mapObjects { o ->
            transactions += TransactionEntity(
                id = o.getString("id"),
                workspaceId = o.getString("workspaceId"),
                type = o.getString("type"),
                occurredAtUtc = o.getLong("occurredAtUtc"),
                amountMinor = o.getLong("amountMinor"),
                feeMinor = o.optLong("feeMinor", 0L),
                currency = o.optString("currency", "IDR"),
                accountId = o.getString("accountId"),
                toAccountId = if (o.has("toAccountId")) o.getString("toAccountId") else null,
                categoryId = if (o.has("categoryId")) o.getString("categoryId") else null,
                journalId = o.getString("journalId"),
                referenceTxId = if (o.has("referenceTxId")) o.getString("referenceTxId") else null,
                source = o.optString("source", "MANUAL"),
                note = o.optString("note", ""),
                status = o.optString("status", "ACTIVE"),
                revisionNumber = o.optInt("revisionNumber", 1),
                createdAtUtc = o.getLong("createdAtUtc"),
                updatedAtUtc = o.getLong("updatedAtUtc")
            )
        }

        val budgets = mutableListOf<BudgetEntity>()
        root.optJSONArray("budgets")?.mapObjects { o ->
            budgets += BudgetEntity(
                id = o.getString("id"),
                workspaceId = o.getString("workspaceId"),
                yearMonth = o.getString("yearMonth"),
                version = o.optInt("version", 1),
                createdAtUtc = o.getLong("createdAtUtc")
            )
        }

        val budgetLines = mutableListOf<BudgetLineEntity>()
        root.optJSONArray("budget_lines")?.mapObjects { o ->
            budgetLines += BudgetLineEntity(
                id = o.getString("id"),
                budgetId = o.getString("budgetId"),
                workspaceId = o.getString("workspaceId"),
                categoryId = o.getString("categoryId"),
                limitMinor = o.getLong("limitMinor")
            )
        }

        val auditEvents = mutableListOf<AuditEventEntity>()
        root.optJSONArray("audit_events")?.mapObjects { o ->
            auditEvents += AuditEventEntity(
                id = o.getString("id"),
                workspaceId = if (o.has("workspaceId")) o.getString("workspaceId") else null,
                entityType = o.getString("entityType"),
                entityId = o.getString("entityId"),
                action = o.getString("action"),
                summary = o.getString("summary"),
                timestampUtc = o.getLong("timestampUtc")
            )
        }

        return ParsedBackupData(
            workspaces, ledgerAccounts, accounts, categories, journals,
            postings, transactions, budgets, budgetLines, auditEvents
        )
    }
}
