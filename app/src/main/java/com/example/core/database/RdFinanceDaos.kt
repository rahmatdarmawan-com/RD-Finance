package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkspaceDao {
    @Query("SELECT * FROM workspaces ORDER BY archived_at_utc IS NOT NULL, created_at_utc ASC")
    fun observeAll(): Flow<List<WorkspaceEntity>>

    @Query("SELECT * FROM workspaces ORDER BY created_at_utc ASC")
    suspend fun getAll(): List<WorkspaceEntity>

    @Query("SELECT * FROM workspaces WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): WorkspaceEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(workspace: WorkspaceEntity)

    @Update
    suspend fun update(workspace: WorkspaceEntity)

    @Query("DELETE FROM workspaces")
    suspend fun deleteAll()
}

@Dao
interface LedgerDao {
    @Query("SELECT * FROM ledger_accounts WHERE workspace_id = :workspaceId ORDER BY code ASC")
    fun observeLedgerAccounts(workspaceId: String): Flow<List<LedgerAccountEntity>>

    @Query("SELECT * FROM ledger_accounts ORDER BY workspace_id, code ASC")
    suspend fun getAllLedgerAccounts(): List<LedgerAccountEntity>

    @Query("SELECT * FROM ledger_accounts WHERE workspace_id = :workspaceId AND system_role = :role LIMIT 1")
    suspend fun getBySystemRole(workspaceId: String, role: String): LedgerAccountEntity?

    @Query("SELECT * FROM ledger_accounts WHERE id = :id LIMIT 1")
    suspend fun getLedgerAccountById(id: String): LedgerAccountEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLedgerAccount(entity: LedgerAccountEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLedgerAccounts(entities: List<LedgerAccountEntity>)

    @Update
    suspend fun updateLedgerAccount(entity: LedgerAccountEntity)

    @Query("SELECT * FROM journals WHERE workspace_id = :workspaceId ORDER BY entry_date_utc DESC, created_at_utc DESC")
    fun observeJournals(workspaceId: String): Flow<List<JournalEntity>>

    @Query("SELECT * FROM journals ORDER BY entry_date_utc ASC")
    suspend fun getAllJournals(): List<JournalEntity>

    @Query("SELECT * FROM journals WHERE id = :id LIMIT 1")
    suspend fun getJournalById(id: String): JournalEntity?

    @Query("SELECT * FROM journals WHERE tx_id = :txId ORDER BY created_at_utc ASC")
    suspend fun getJournalsForTx(txId: String): List<JournalEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertJournal(entity: JournalEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertJournals(entities: List<JournalEntity>)

    @Update
    suspend fun updateJournal(entity: JournalEntity)

    @Query("SELECT * FROM postings WHERE workspace_id = :workspaceId")
    fun observePostings(workspaceId: String): Flow<List<PostingEntity>>

    @Query("SELECT * FROM postings")
    suspend fun getAllPostings(): List<PostingEntity>

    @Query("SELECT * FROM postings WHERE journal_id = :journalId")
    suspend fun getPostingsForJournal(journalId: String): List<PostingEntity>

    @Query("SELECT * FROM postings WHERE journal_id IN (:journalIds)")
    suspend fun getPostingsForJournals(journalIds: List<String>): List<PostingEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPostings(entities: List<PostingEntity>)

    @Query("SELECT COALESCE(SUM(debit_minor), 0) FROM postings WHERE workspace_id = :workspaceId")
    suspend fun sumDebitsForWorkspace(workspaceId: String): Long

    @Query("SELECT COALESCE(SUM(credit_minor), 0) FROM postings WHERE workspace_id = :workspaceId")
    suspend fun sumCreditsForWorkspace(workspaceId: String): Long

    @Query("DELETE FROM postings")
    suspend fun deleteAllPostings()

    @Query("DELETE FROM journals")
    suspend fun deleteAllJournals()

    @Query("DELETE FROM ledger_accounts")
    suspend fun deleteAllLedgerAccounts()
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE workspace_id = :workspaceId ORDER BY archived_at_utc IS NOT NULL, created_at_utc ASC")
    fun observeByWorkspace(workspaceId: String): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE workspace_id = :workspaceId ORDER BY created_at_utc ASC")
    suspend fun getByWorkspace(workspaceId: String): List<AccountEntity>

    @Query("SELECT * FROM accounts ORDER BY workspace_id, created_at_utc ASC")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entities: List<AccountEntity>)

    @Update
    suspend fun update(entity: AccountEntity)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE workspace_id = :workspaceId ORDER BY type ASC, archived_at_utc IS NOT NULL, name ASC")
    fun observeByWorkspace(workspaceId: String): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE workspace_id = :workspaceId ORDER BY type ASC, name ASC")
    suspend fun getByWorkspace(workspaceId: String): List<CategoryEntity>

    @Query("SELECT * FROM categories ORDER BY workspace_id, type, name ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entities: List<CategoryEntity>)

    @Update
    suspend fun update(entity: CategoryEntity)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE workspace_id = :workspaceId ORDER BY occurred_at_utc DESC, created_at_utc DESC")
    fun observeByWorkspace(workspaceId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE workspace_id = :workspaceId ORDER BY occurred_at_utc DESC, created_at_utc DESC")
    suspend fun getByWorkspace(workspaceId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions ORDER BY occurred_at_utc ASC")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TransactionEntity?

    @Query("SELECT COUNT(*) FROM transactions WHERE account_id = :accountId OR to_account_id = :accountId")
    suspend fun countForAccount(accountId: String): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE category_id = :categoryId")
    suspend fun countForCategory(categoryId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entities: List<TransactionEntity>)

    @Update
    suspend fun update(entity: TransactionEntity)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE workspace_id = :workspaceId AND year_month = :yearMonth LIMIT 1")
    fun observeBudget(workspaceId: String, yearMonth: String): Flow<BudgetEntity?>

    @Query("SELECT * FROM budgets WHERE workspace_id = :workspaceId AND year_month = :yearMonth LIMIT 1")
    suspend fun getBudget(workspaceId: String, yearMonth: String): BudgetEntity?

    @Query("SELECT * FROM budgets")
    suspend fun getAllBudgets(): List<BudgetEntity>

    @Query("SELECT * FROM budget_lines WHERE workspace_id = :workspaceId")
    fun observeBudgetLines(workspaceId: String): Flow<List<BudgetLineEntity>>

    @Query("SELECT * FROM budget_lines WHERE budget_id = :budgetId")
    suspend fun getLinesForBudget(budgetId: String): List<BudgetLineEntity>

    @Query("SELECT * FROM budget_lines")
    suspend fun getAllBudgetLines(): List<BudgetLineEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBudget(entity: BudgetEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBudgets(entities: List<BudgetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudgetLine(entity: BudgetLineEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBudgetLines(entities: List<BudgetLineEntity>)

    @Query("DELETE FROM budget_lines WHERE budget_id = :budgetId AND category_id = :categoryId")
    suspend fun deleteBudgetLine(budgetId: String, categoryId: String)

    @Query("DELETE FROM budget_lines")
    suspend fun deleteAllBudgetLines()

    @Query("DELETE FROM budgets")
    suspend fun deleteAllBudgets()
}

@Dao
interface AuditDao {
    @Query("SELECT * FROM audit_events ORDER BY timestamp_utc DESC LIMIT 200")
    fun observeRecent(): Flow<List<AuditEventEntity>>

    @Query("SELECT * FROM audit_events ORDER BY timestamp_utc ASC")
    suspend fun getAll(): List<AuditEventEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: AuditEventEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entities: List<AuditEventEntity>)

    @Query("DELETE FROM audit_events")
    suspend fun deleteAll()
}

@Dao
interface BackupManifestDao {
    @Query("SELECT * FROM backup_manifests ORDER BY created_at_utc DESC LIMIT 50")
    fun observeAll(): Flow<List<BackupManifestEntity>>

    @Query("SELECT * FROM backup_manifests ORDER BY created_at_utc ASC")
    suspend fun getAll(): List<BackupManifestEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: BackupManifestEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entities: List<BackupManifestEntity>)

    @Query("DELETE FROM backup_manifests")
    suspend fun deleteAll()
}
