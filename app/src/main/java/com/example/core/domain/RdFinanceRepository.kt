package com.example.core.domain

import androidx.room.withTransaction
import com.example.core.common.CurrencyFormatter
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

sealed class DomainResult<out T> {
    data class Success<T>(val data: T) : DomainResult<T>()
    data class Error(val message: String) : DomainResult<Nothing>()
}

/**
 * Single source of truth repository managing atomic double-entry ledger writes on Room.
 * Guarantees balanced postings, strict workspace isolation, immutable audit trail, and safe archiving.
 */
class RdFinanceRepository(private val database: RdFinanceDatabase) {

    private val workspaceDao = database.workspaceDao()
    private val ledgerDao = database.ledgerDao()
    private val accountDao = database.accountDao()
    private val categoryDao = database.categoryDao()
    private val txDao = database.transactionDao()
    private val budgetDao = database.budgetDao()
    private val auditDao = database.auditDao()
    private val backupDao = database.backupManifestDao()

    fun observeWorkspaces(): Flow<List<WorkspaceEntity>> = workspaceDao.observeAll()
    fun observeBackupManifests(): Flow<List<BackupManifestEntity>> = backupDao.observeAll()
    fun observeAuditEvents(): Flow<List<AuditEventEntity>> = auditDao.observeRecent()

    fun observeWorkspaceSnapshot(workspaceId: String, yearMonth: String): Flow<WorkspaceSnapshot?> {
        return combine(
            workspaceDao.observeAll(),
            accountDao.observeByWorkspace(workspaceId),
            categoryDao.observeByWorkspace(workspaceId),
            ledgerDao.observeLedgerAccounts(workspaceId),
            ledgerDao.observeJournals(workspaceId),
            ledgerDao.observePostings(workspaceId),
            txDao.observeByWorkspace(workspaceId),
            budgetDao.observeBudget(workspaceId, yearMonth),
            budgetDao.observeBudgetLines(workspaceId)
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            val workspaces = values[0] as List<WorkspaceEntity>
            val ws = workspaces.firstOrNull { it.id == workspaceId } ?: return@combine null
            @Suppress("UNCHECKED_CAST")
            val accounts = values[1] as List<AccountEntity>
            @Suppress("UNCHECKED_CAST")
            val categories = values[2] as List<CategoryEntity>
            @Suppress("UNCHECKED_CAST")
            val ledgerAccounts = values[3] as List<LedgerAccountEntity>
            @Suppress("UNCHECKED_CAST")
            val journals = values[4] as List<JournalEntity>
            @Suppress("UNCHECKED_CAST")
            val postings = values[5] as List<PostingEntity>
            @Suppress("UNCHECKED_CAST")
            val txs = values[6] as List<TransactionEntity>
            val budget = values[7] as BudgetEntity?
            @Suppress("UNCHECKED_CAST")
            val allBudgetLines = values[8] as List<BudgetLineEntity>

            val limits = if (budget != null) {
                allBudgetLines.filter { it.budgetId == budget.id }.associate { it.categoryId to it.limitMinor }
            } else {
                emptyMap()
            }

            WorkspaceSnapshot(
                workspace = ws,
                accounts = accounts,
                categories = categories,
                ledgerAccounts = ledgerAccounts,
                journals = journals,
                postings = postings,
                transactions = txs,
                budgetLimitsByCategory = limits,
                yearMonth = yearMonth
            )
        }
    }

    suspend fun getWorkspaceSnapshotOnce(workspaceId: String, yearMonth: String): WorkspaceSnapshot? {
        val ws = workspaceDao.getById(workspaceId) ?: return null
        val budget = budgetDao.getBudget(workspaceId, yearMonth)
        val limits = if (budget != null) {
            budgetDao.getLinesForBudget(budget.id).associate { it.categoryId to it.limitMinor }
        } else {
            emptyMap()
        }
        return WorkspaceSnapshot(
            workspace = ws,
            accounts = accountDao.getByWorkspace(workspaceId),
            categories = categoryDao.getByWorkspace(workspaceId),
            ledgerAccounts = ledgerDao.getAllLedgerAccounts().filter { it.workspaceId == workspaceId },
            journals = ledgerDao.getAllJournals().filter { it.workspaceId == workspaceId },
            postings = ledgerDao.getAllPostings().filter { it.workspaceId == workspaceId },
            transactions = txDao.getByWorkspace(workspaceId),
            budgetLimitsByCategory = limits,
            yearMonth = yearMonth
        )
    }

    /** Creates an isolated workspace with system ledger accounts and optional default Indonesian categories. Zero fake balances. */
    suspend fun createWorkspace(
        name: String,
        type: WorkspaceType,
        includeDefaultCategories: Boolean = true
    ): DomainResult<WorkspaceEntity> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return DomainResult.Error("Nama workspace wajib diisi.")
        if (trimmed.length > 60) return DomainResult.Error("Nama workspace maksimal 60 karakter.")

        val now = System.currentTimeMillis()
        val ws = WorkspaceEntity(
            id = UUID.randomUUID().toString(),
            type = type.name,
            name = trimmed,
            currency = "IDR",
            createdAtUtc = now
        )

        return runAtomic {
            workspaceDao.insert(ws)
            // System equity and fee expense ledger accounts
            ledgerDao.insertLedgerAccounts(
                listOf(
                    LedgerAccountEntity(
                        id = UUID.randomUUID().toString(),
                        workspaceId = ws.id,
                        code = "3000",
                        name = "Ekuitas Saldo Awal",
                        classification = "EQUITY",
                        systemRole = LedgerRoles.OPENING_EQUITY
                    ),
                    LedgerAccountEntity(
                        id = UUID.randomUUID().toString(),
                        workspaceId = ws.id,
                        code = "5900",
                        name = "Biaya Administrasi Transfer",
                        classification = "EXPENSE",
                        systemRole = LedgerRoles.TRANSFER_FEE_EXPENSE
                    )
                )
            )
            if (includeDefaultCategories) {
                var incSeq = 1
                var expSeq = 1
                val seeds = DefaultCategorySeeds.forWorkspaceType(type)
                for (seed in seeds) {
                    val code = if (seed.type == CategoryType.INCOME) {
                        "4${(incSeq++).toString().padStart(3, '0')}"
                    } else {
                        "5${(expSeq++).toString().padStart(3, '0')}"
                    }
                    val ledgerAcc = LedgerAccountEntity(
                        id = UUID.randomUUID().toString(),
                        workspaceId = ws.id,
                        code = code,
                        name = seed.name,
                        classification = seed.type.name
                    )
                    ledgerDao.insertLedgerAccount(ledgerAcc)
                    categoryDao.insert(
                        CategoryEntity(
                            id = UUID.randomUUID().toString(),
                            workspaceId = ws.id,
                            name = seed.name,
                            type = seed.type.name,
                            iconKey = seed.iconKey,
                            colorHex = seed.colorHex,
                            ledgerAccountId = ledgerAcc.id,
                            isSystem = true
                        )
                    )
                }
            }
            auditDao.insert(
                AuditEventEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = ws.id,
                    entityType = "WORKSPACE",
                    entityId = ws.id,
                    action = "CREATE",
                    summary = "Workspace '${ws.name}' (${type.labelId}) dibuat",
                    timestampUtc = now
                )
            )
            ws
        }
    }

    suspend fun renameWorkspace(workspaceId: String, newName: String): DomainResult<Unit> {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return DomainResult.Error("Nama workspace wajib diisi.")
        return runAtomic {
            val ws = workspaceDao.getById(workspaceId) ?: error("Workspace tidak ditemukan.")
            workspaceDao.update(ws.copy(name = trimmed))
            auditDao.insert(
                AuditEventEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = ws.id,
                    entityType = "WORKSPACE",
                    entityId = ws.id,
                    action = "RENAME",
                    summary = "Workspace diubah menjadi '$trimmed'",
                    timestampUtc = System.currentTimeMillis()
                )
            )
        }
    }

    /** Creates an IDR account; optional openingBalanceMinor posts Dr Asset / Cr Opening Equity (NOT income). */
    suspend fun createAccount(
        workspaceId: String,
        name: String,
        kind: AccountKind,
        openingBalanceMinor: Long = 0L,
        openingDateUtc: Long = System.currentTimeMillis()
    ): DomainResult<AccountEntity> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return DomainResult.Error("Nama rekening wajib diisi.")
        if (openingBalanceMinor < 0L || openingBalanceMinor > CurrencyFormatter.MAX_SAFE_IDR_AMOUNT) {
            return DomainResult.Error("Saldo awal tidak valid.")
        }

        val now = System.currentTimeMillis()
        return runAtomic {
            workspaceDao.getById(workspaceId) ?: error("Workspace tidak ditemukan.")
            val existingCount = accountDao.getByWorkspace(workspaceId).size + 1
            val ledgerCode = "1${existingCount.toString().padStart(3, '0')}-${UUID.randomUUID().toString().take(4)}"
            val ledgerAcc = LedgerAccountEntity(
                id = UUID.randomUUID().toString(),
                workspaceId = workspaceId,
                code = ledgerCode,
                name = trimmed,
                classification = "ASSET"
            )
            ledgerDao.insertLedgerAccount(ledgerAcc)

            val account = AccountEntity(
                id = UUID.randomUUID().toString(),
                workspaceId = workspaceId,
                name = trimmed,
                kind = kind.name,
                currency = "IDR",
                ledgerAccountId = ledgerAcc.id,
                createdAtUtc = now
            )
            accountDao.insert(account)

            if (openingBalanceMinor > 0L) {
                val equity = ledgerDao.getBySystemRole(workspaceId, LedgerRoles.OPENING_EQUITY)
                    ?: error("Akun ekuitas saldo awal tidak ditemukan.")
                val txId = UUID.randomUUID().toString()
                val journalId = UUID.randomUUID().toString()
                val journal = JournalEntity(
                    id = journalId,
                    workspaceId = workspaceId,
                    txId = txId,
                    entryDateUtc = openingDateUtc,
                    description = "Saldo awal $trimmed",
                    status = "POSTED",
                    createdAtUtc = now
                )
                val postings = listOf(
                    PostingEntity(UUID.randomUUID().toString(), journalId, workspaceId, ledgerAcc.id, openingBalanceMinor, 0L),
                    PostingEntity(UUID.randomUUID().toString(), journalId, workspaceId, equity.id, 0L, openingBalanceMinor)
                )
                require(LedgerCalculator.verifyPostingsBalanced(postings)) { "Jurnal saldo awal tidak seimbang." }
                ledgerDao.insertJournal(journal)
                ledgerDao.insertPostings(postings)
                txDao.insert(
                    TransactionEntity(
                        id = txId,
                        workspaceId = workspaceId,
                        type = TransactionType.OPENING_BALANCE.name,
                        occurredAtUtc = openingDateUtc,
                        amountMinor = openingBalanceMinor,
                        feeMinor = 0L,
                        currency = "IDR",
                        accountId = account.id,
                        journalId = journalId,
                        source = "MANUAL",
                        note = "Saldo awal rekening (bukan pendapatan)",
                        status = "ACTIVE",
                        revisionNumber = 1,
                        createdAtUtc = now,
                        updatedAtUtc = now
                    )
                )
            }

            auditDao.insert(
                AuditEventEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = workspaceId,
                    entityType = "ACCOUNT",
                    entityId = account.id,
                    action = "CREATE",
                    summary = "Rekening '${account.name}' (${kind.labelId}) ditambahkan",
                    timestampUtc = now
                )
            )
            account
        }
    }

    suspend fun updateAccount(accountId: String, name: String, kind: AccountKind): DomainResult<Unit> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return DomainResult.Error("Nama rekening wajib diisi.")
        return runAtomic {
            val acc = accountDao.getById(accountId) ?: error("Rekening tidak ditemukan.")
            accountDao.update(acc.copy(name = trimmed, kind = kind.name))
            ledgerDao.getLedgerAccountById(acc.ledgerAccountId)?.let { ledger ->
                ledgerDao.updateLedgerAccount(ledger.copy(name = trimmed))
            }
        }
    }

    suspend fun setAccountArchived(accountId: String, archived: Boolean): DomainResult<Unit> {
        return runAtomic {
            val acc = accountDao.getById(accountId) ?: error("Rekening tidak ditemukan.")
            accountDao.update(acc.copy(archivedAtUtc = if (archived) System.currentTimeMillis() else null))
            auditDao.insert(
                AuditEventEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = acc.workspaceId,
                    entityType = "ACCOUNT",
                    entityId = acc.id,
                    action = if (archived) "ARCHIVE" else "UNARCHIVE",
                    summary = "Rekening '${acc.name}' ${if (archived) "diarsipkan" else "diaktifkan kembali"}",
                    timestampUtc = System.currentTimeMillis()
                )
            )
        }
    }

    /** Blocks deleting accounts that have transaction history; instructs user to archive instead. */
    suspend fun deleteAccountIfUnused(accountId: String): DomainResult<Unit> {
        return runAtomic {
            val acc = accountDao.getById(accountId) ?: error("Rekening tidak ditemukan.")
            val txCount = txDao.countForAccount(accountId)
            if (txCount > 0) {
                error("Rekening '${acc.name}' memiliki $txCount histori transaksi dan tidak dapat dihapus. Silakan arsipkan.")
            }
            accountDao.deleteById(accountId)
            auditDao.insert(
                AuditEventEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = acc.workspaceId,
                    entityType = "ACCOUNT",
                    entityId = acc.id,
                    action = "DELETE",
                    summary = "Rekening kosong '${acc.name}' dihapus",
                    timestampUtc = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun createCategory(
        workspaceId: String,
        name: String,
        type: CategoryType,
        iconKey: String = "label",
        colorHex: String = "#174E38"
    ): DomainResult<CategoryEntity> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return DomainResult.Error("Nama kategori wajib diisi.")
        return runAtomic {
            workspaceDao.getById(workspaceId) ?: error("Workspace tidak ditemukan.")
            val prefix = if (type == CategoryType.INCOME) "4" else "5"
            val code = "$prefix-${UUID.randomUUID().toString().take(6)}"
            val ledger = LedgerAccountEntity(
                id = UUID.randomUUID().toString(),
                workspaceId = workspaceId,
                code = code,
                name = trimmed,
                classification = type.name
            )
            ledgerDao.insertLedgerAccount(ledger)
            val cat = CategoryEntity(
                id = UUID.randomUUID().toString(),
                workspaceId = workspaceId,
                name = trimmed,
                type = type.name,
                iconKey = iconKey,
                colorHex = colorHex,
                ledgerAccountId = ledger.id,
                isSystem = false
            )
            categoryDao.insert(cat)
            cat
        }
    }

    suspend fun setCategoryArchived(categoryId: String, archived: Boolean): DomainResult<Unit> {
        return runAtomic {
            val cat = categoryDao.getById(categoryId) ?: error("Kategori tidak ditemukan.")
            categoryDao.update(cat.copy(archivedAtUtc = if (archived) System.currentTimeMillis() else null))
        }
    }

    suspend fun recordTransaction(
        workspaceId: String,
        type: TransactionType,
        amountMinor: Long,
        feeMinor: Long = 0L,
        accountId: String,
        toAccountId: String? = null,
        categoryId: String? = null,
        occurredAtUtc: Long = System.currentTimeMillis(),
        note: String = "",
        referenceTxId: String? = null
    ): DomainResult<TransactionEntity> {
        if (amountMinor <= 0L || amountMinor > CurrencyFormatter.MAX_SAFE_IDR_AMOUNT) {
            return DomainResult.Error("Nominal wajib berupa rupiah bulat lebih dari Rp0.")
        }
        if (feeMinor < 0L || feeMinor > CurrencyFormatter.MAX_SAFE_IDR_AMOUNT) {
            return DomainResult.Error("Biaya transfer tidak valid.")
        }
        val cleanNote = note.trim().take(240)
        val now = System.currentTimeMillis()

        return runAtomic {
            val txId = UUID.randomUUID().toString()
            val journalId = UUID.randomUUID().toString()
            val fromAccount = accountDao.getById(accountId) ?: error("Rekening sumber tidak ditemukan.")
            require(fromAccount.workspaceId == workspaceId) { "Transfer/transaksi lintas workspace diblokir." }

            val postings = buildPostingsForTx(
                workspaceId = workspaceId,
                journalId = journalId,
                type = type,
                amountMinor = amountMinor,
                feeMinor = feeMinor,
                fromAccount = fromAccount,
                toAccountId = toAccountId,
                categoryId = categoryId
            )

            require(LedgerCalculator.verifyPostingsBalanced(postings)) {
                "Gagal verifikasi: total debit harus sama dengan total kredit."
            }

            val description = cleanNote.ifEmpty { type.labelId }
            val journal = JournalEntity(
                id = journalId,
                workspaceId = workspaceId,
                txId = txId,
                entryDateUtc = occurredAtUtc,
                description = description,
                status = "POSTED",
                createdAtUtc = now
            )
            ledgerDao.insertJournal(journal)
            ledgerDao.insertPostings(postings)

            val tx = TransactionEntity(
                id = txId,
                workspaceId = workspaceId,
                type = type.name,
                occurredAtUtc = occurredAtUtc,
                amountMinor = amountMinor,
                feeMinor = if (type == TransactionType.TRANSFER) feeMinor else 0L,
                currency = "IDR",
                accountId = accountId,
                toAccountId = if (type == TransactionType.TRANSFER) toAccountId else null,
                categoryId = if (type == TransactionType.TRANSFER || type == TransactionType.OPENING_BALANCE) null else categoryId,
                journalId = journalId,
                referenceTxId = referenceTxId,
                source = "MANUAL",
                note = cleanNote,
                status = TransactionStatus.ACTIVE.name,
                revisionNumber = 1,
                createdAtUtc = now,
                updatedAtUtc = now
            )
            txDao.insert(tx)
            auditDao.insert(
                AuditEventEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = workspaceId,
                    entityType = "TRANSACTION",
                    entityId = txId,
                    action = "CREATE_${type.name}",
                    summary = "${type.labelId} ${CurrencyFormatter.formatIdr(amountMinor)}",
                    timestampUtc = now
                )
            )
            tx
        }
    }

    /** Atomically edits a transaction by posting a full reversal journal for the old entry and a fresh balanced journal. */
    suspend fun editTransaction(
        txId: String,
        amountMinor: Long,
        feeMinor: Long = 0L,
        accountId: String,
        toAccountId: String? = null,
        categoryId: String? = null,
        occurredAtUtc: Long,
        note: String
    ): DomainResult<TransactionEntity> {
        if (amountMinor <= 0L || amountMinor > CurrencyFormatter.MAX_SAFE_IDR_AMOUNT) {
            return DomainResult.Error("Nominal wajib berupa rupiah bulat lebih dari Rp0.")
        }
        val cleanNote = note.trim().take(240)
        val now = System.currentTimeMillis()

        return runAtomic {
            val existing = txDao.getById(txId) ?: error("Transaksi tidak ditemukan.")
            require(existing.status == TransactionStatus.ACTIVE.name) {
                "Transaksi yang sudah dibatalkan tidak dapat diubah."
            }
            val type = TransactionType.fromCode(existing.type)
            val fromAccount = accountDao.getById(accountId) ?: error("Rekening tidak ditemukan.")
            require(fromAccount.workspaceId == existing.workspaceId) {
                "Transaksi lintas workspace diblokir."
            }

            // 1. Reverse old journal immutably
            reverseJournalInternal(existing.journalId, existing.workspaceId, existing.id, now, "Revisi #${existing.revisionNumber + 1}")

            // 2. Post fresh balanced journal
            val newJournalId = UUID.randomUUID().toString()
            val newPostings = buildPostingsForTx(
                workspaceId = existing.workspaceId,
                journalId = newJournalId,
                type = type,
                amountMinor = amountMinor,
                feeMinor = if (type == TransactionType.TRANSFER) feeMinor else 0L,
                fromAccount = fromAccount,
                toAccountId = toAccountId,
                categoryId = categoryId
            )
            require(LedgerCalculator.verifyPostingsBalanced(newPostings)) {
                "Jurnal revisi tidak seimbang."
            }
            ledgerDao.insertJournal(
                JournalEntity(
                    id = newJournalId,
                    workspaceId = existing.workspaceId,
                    txId = existing.id,
                    entryDateUtc = occurredAtUtc,
                    description = cleanNote.ifEmpty { "${type.labelId} (revisi #${existing.revisionNumber + 1})" },
                    status = "POSTED",
                    createdAtUtc = now
                )
            )
            ledgerDao.insertPostings(newPostings)

            // 3. Update transaction pointing to latest journal with revisionNumber incremented
            val updated = existing.copy(
                occurredAtUtc = occurredAtUtc,
                amountMinor = amountMinor,
                feeMinor = if (type == TransactionType.TRANSFER) feeMinor else 0L,
                accountId = accountId,
                toAccountId = if (type == TransactionType.TRANSFER) toAccountId else null,
                categoryId = if (type == TransactionType.TRANSFER || type == TransactionType.OPENING_BALANCE) null else categoryId,
                journalId = newJournalId,
                note = cleanNote,
                revisionNumber = existing.revisionNumber + 1,
                updatedAtUtc = now
            )
            txDao.update(updated)
            auditDao.insert(
                AuditEventEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = existing.workspaceId,
                    entityType = "TRANSACTION",
                    entityId = existing.id,
                    action = "EDIT_REV_${updated.revisionNumber}",
                    summary = "Revisi ${type.labelId}: ${CurrencyFormatter.formatIdr(existing.amountMinor)} -> ${CurrencyFormatter.formatIdr(amountMinor)}",
                    timestampUtc = now
                )
            )
            updated
        }
    }

    /** Voids a transaction atomically using a balanced reversal journal (no double-counting, audit trail preserved). */
    suspend fun voidTransaction(txId: String, reason: String = "Dibatalkan pengguna"): DomainResult<Unit> {
        val now = System.currentTimeMillis()
        return runAtomic {
            val existing = txDao.getById(txId) ?: error("Transaksi tidak ditemukan.")
            require(existing.status == TransactionStatus.ACTIVE.name) {
                "Transaksi sudah dibatalkan sebelumnya."
            }
            reverseJournalInternal(existing.journalId, existing.workspaceId, existing.id, now, reason)
            txDao.update(existing.copy(status = TransactionStatus.VOIDED.name, updatedAtUtc = now))
            auditDao.insert(
                AuditEventEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = existing.workspaceId,
                    entityType = "TRANSACTION",
                    entityId = existing.id,
                    action = "VOID",
                    summary = "Transaksi ${CurrencyFormatter.formatIdr(existing.amountMinor)} dibatalkan",
                    timestampUtc = now
                )
            )
        }
    }

    /** Upserts a monthly budget limit for an expense category. Passing 0 deletes the budget line. */
    suspend fun upsertBudgetLimit(
        workspaceId: String,
        yearMonth: String,
        categoryId: String,
        limitMinor: Long
    ): DomainResult<Unit> {
        if (limitMinor < 0L || limitMinor > CurrencyFormatter.MAX_SAFE_IDR_AMOUNT) {
            return DomainResult.Error("Batas anggaran tidak valid.")
        }
        return runAtomic {
            val existingBudget = budgetDao.getBudget(workspaceId, yearMonth)
            val budget = existingBudget ?: BudgetEntity(
                id = UUID.randomUUID().toString(),
                workspaceId = workspaceId,
                yearMonth = yearMonth,
                version = 1,
                createdAtUtc = System.currentTimeMillis()
            ).also { budgetDao.insertBudget(it) }

            if (limitMinor == 0L) {
                budgetDao.deleteBudgetLine(budget.id, categoryId)
            } else {
                budgetDao.upsertBudgetLine(
                    BudgetLineEntity(
                        id = "${budget.id}_$categoryId",
                        budgetId = budget.id,
                        workspaceId = workspaceId,
                        categoryId = categoryId,
                        limitMinor = limitMinor
                    )
                )
            }
        }
    }

    suspend fun recordBackupManifest(manifest: BackupManifestEntity) {
        backupDao.insert(manifest)
    }

    suspend fun verifyAllWorkspacesBalanced(): Boolean {
        val workspaces = workspaceDao.getAll()
        return workspaces.all { ws ->
            val d = ledgerDao.sumDebitsForWorkspace(ws.id)
            val c = ledgerDao.sumCreditsForWorkspace(ws.id)
            d == c
        }
    }

    suspend fun wipeAllLocalData() {
        database.withTransaction {
            txDao.deleteAll()
            budgetDao.deleteAllBudgetLines()
            budgetDao.deleteAllBudgets()
            postingDeleteAll()
            accountDao.deleteAll()
            categoryDao.deleteAll()
            ledgerDao.deleteAllLedgerAccounts()
            auditDao.deleteAll()
            backupDao.deleteAll()
            workspaceDao.deleteAll()
        }
    }

    private suspend fun postingDeleteAll() {
        ledgerDao.deleteAllPostings()
        ledgerDao.deleteAllJournals()
    }

    private suspend fun reverseJournalInternal(
        journalId: String,
        workspaceId: String,
        txId: String,
        now: Long,
        reason: String
    ) {
        val originalJournal = ledgerDao.getJournalById(journalId) ?: error("Jurnal asal tidak ditemukan.")
        val originalPostings = ledgerDao.getPostingsForJournal(journalId)
        val revJournalId = UUID.randomUUID().toString()
        val reversalPostings = originalPostings.map { p ->
            PostingEntity(
                id = UUID.randomUUID().toString(),
                journalId = revJournalId,
                workspaceId = workspaceId,
                ledgerAccountId = p.ledgerAccountId,
                debitMinor = p.creditMinor, // Swap Dr/Cr
                creditMinor = p.debitMinor
            )
        }
        require(LedgerCalculator.verifyPostingsBalanced(reversalPostings)) {
            "Jurnal pembalik tidak seimbang."
        }
        ledgerDao.updateJournal(originalJournal.copy(status = "REVERSED"))
        ledgerDao.insertJournal(
            JournalEntity(
                id = revJournalId,
                workspaceId = workspaceId,
                txId = txId,
                entryDateUtc = now,
                description = "Pembalik: $reason",
                status = "POSTED",
                reversalOfJournalId = originalJournal.id,
                createdAtUtc = now
            )
        )
        ledgerDao.insertPostings(reversalPostings)
    }

    private suspend fun buildPostingsForTx(
        workspaceId: String,
        journalId: String,
        type: TransactionType,
        amountMinor: Long,
        feeMinor: Long,
        fromAccount: AccountEntity,
        toAccountId: String?,
        categoryId: String?
    ): List<PostingEntity> {
        return when (type) {
            TransactionType.OPENING_BALANCE -> {
                val equity = ledgerDao.getBySystemRole(workspaceId, LedgerRoles.OPENING_EQUITY)
                    ?: error("Akun ekuitas saldo awal tidak ditemukan.")
                listOf(
                    PostingEntity(UUID.randomUUID().toString(), journalId, workspaceId, fromAccount.ledgerAccountId, amountMinor, 0L),
                    PostingEntity(UUID.randomUUID().toString(), journalId, workspaceId, equity.id, 0L, amountMinor)
                )
            }
            TransactionType.INCOME -> {
                requireNotNull(categoryId) { "Pilih kategori pemasukan." }
                val cat = categoryDao.getById(categoryId) ?: error("Kategori tidak ditemukan.")
                require(cat.workspaceId == workspaceId) { "Kategori lintas workspace tidak diizinkan." }
                require(cat.type == CategoryType.INCOME.name) { "Gunakan kategori pemasukan." }
                listOf(
                    PostingEntity(UUID.randomUUID().toString(), journalId, workspaceId, fromAccount.ledgerAccountId, amountMinor, 0L),
                    PostingEntity(UUID.randomUUID().toString(), journalId, workspaceId, cat.ledgerAccountId, 0L, amountMinor)
                )
            }
            TransactionType.EXPENSE -> {
                requireNotNull(categoryId) { "Pilih kategori pengeluaran." }
                val cat = categoryDao.getById(categoryId) ?: error("Kategori tidak ditemukan.")
                require(cat.workspaceId == workspaceId) { "Kategori lintas workspace tidak diizinkan." }
                require(cat.type == CategoryType.EXPENSE.name) { "Gunakan kategori pengeluaran." }
                listOf(
                    PostingEntity(UUID.randomUUID().toString(), journalId, workspaceId, cat.ledgerAccountId, amountMinor, 0L),
                    PostingEntity(UUID.randomUUID().toString(), journalId, workspaceId, fromAccount.ledgerAccountId, 0L, amountMinor)
                )
            }
            TransactionType.REFUND -> {
                requireNotNull(categoryId) { "Pilih kategori asal untuk refund." }
                val cat = categoryDao.getById(categoryId) ?: error("Kategori tidak ditemukan.")
                require(cat.workspaceId == workspaceId) { "Kategori lintas workspace tidak diizinkan." }
                // Refund increases cash/bank asset and credits expense category (reducing net expense)
                listOf(
                    PostingEntity(UUID.randomUUID().toString(), journalId, workspaceId, fromAccount.ledgerAccountId, amountMinor, 0L),
                    PostingEntity(UUID.randomUUID().toString(), journalId, workspaceId, cat.ledgerAccountId, 0L, amountMinor)
                )
            }
            TransactionType.TRANSFER -> {
                requireNotNull(toAccountId) { "Pilih rekening tujuan." }
                require(toAccountId != fromAccount.id) { "Rekening asal dan tujuan tidak boleh sama." }
                val toAccount = accountDao.getById(toAccountId) ?: error("Rekening tujuan tidak ditemukan.")
                require(toAccount.workspaceId == workspaceId) { "Transfer hanya dapat dilakukan antar rekening dalam ruang yang sama." }
                val list = mutableListOf(
                    PostingEntity(UUID.randomUUID().toString(), journalId, workspaceId, toAccount.ledgerAccountId, amountMinor, 0L),
                    PostingEntity(UUID.randomUUID().toString(), journalId, workspaceId, fromAccount.ledgerAccountId, 0L, amountMinor)
                )
                if (feeMinor > 0L) {
                    val feeLedger = ledgerDao.getBySystemRole(workspaceId, LedgerRoles.TRANSFER_FEE_EXPENSE)
                        ?: error("Akun biaya transfer tidak ditemukan.")
                    list.add(PostingEntity(UUID.randomUUID().toString(), journalId, workspaceId, feeLedger.id, feeMinor, 0L))
                    list.add(PostingEntity(UUID.randomUUID().toString(), journalId, workspaceId, fromAccount.ledgerAccountId, 0L, feeMinor))
                }
                list
            }
        }
    }

    private suspend fun <T> runAtomic(block: suspend () -> T): DomainResult<T> {
        return try {
            val result = database.withTransaction { block() }
            DomainResult.Success(result)
        } catch (e: Exception) {
            DomainResult.Error(e.message ?: "Terjadi kesalahan saat menyimpan ke database terenkripsi.")
        }
    }
}
