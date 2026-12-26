package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "workspaces")
data class WorkspaceEntity(
    @PrimaryKey val id: String,
    val type: String, // PERSONAL, FAMILY, ORGANIZATION, BUSINESS, PROJECT
    val name: String,
    val currency: String = "IDR",
    @ColumnInfo(name = "created_at_utc") val createdAtUtc: Long,
    @ColumnInfo(name = "archived_at_utc") val archivedAtUtc: Long? = null
)

@Entity(
    tableName = "ledger_accounts",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspace_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["workspace_id"]),
        Index(value = ["workspace_id", "code"], unique = true)
    ]
)
data class LedgerAccountEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    val code: String,
    val name: String,
    val classification: String, // ASSET, EQUITY, INCOME, EXPENSE
    @ColumnInfo(name = "system_role") val systemRole: String? = null // OPENING_EQUITY, TRANSFER_FEE_EXPENSE
)

@Entity(
    tableName = "accounts",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspace_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = LedgerAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["ledger_account_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["workspace_id"]),
        Index(value = ["ledger_account_id"], unique = true)
    ]
)
data class AccountEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    val name: String,
    val kind: String, // CASH, BANK, EWALLET, INVESTMENT
    val currency: String = "IDR",
    @ColumnInfo(name = "ledger_account_id") val ledgerAccountId: String,
    @ColumnInfo(name = "created_at_utc") val createdAtUtc: Long,
    @ColumnInfo(name = "archived_at_utc") val archivedAtUtc: Long? = null
)

@Entity(
    tableName = "categories",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspace_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = LedgerAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["ledger_account_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["workspace_id"]),
        Index(value = ["ledger_account_id"], unique = true)
    ]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    val name: String,
    val type: String, // INCOME, EXPENSE
    @ColumnInfo(name = "icon_key") val iconKey: String,
    @ColumnInfo(name = "color_hex") val colorHex: String,
    @ColumnInfo(name = "ledger_account_id") val ledgerAccountId: String,
    @ColumnInfo(name = "is_system") val isSystem: Boolean = false,
    @ColumnInfo(name = "archived_at_utc") val archivedAtUtc: Long? = null
)

@Entity(
    tableName = "journals",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspace_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["workspace_id", "entry_date_utc"]),
        Index(value = ["tx_id"]),
        Index(value = ["reversal_of_journal_id"])
    ]
)
data class JournalEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "tx_id") val txId: String?,
    @ColumnInfo(name = "entry_date_utc") val entryDateUtc: Long,
    val description: String,
    val status: String, // POSTED, REVERSED
    @ColumnInfo(name = "reversal_of_journal_id") val reversalOfJournalId: String? = null,
    @ColumnInfo(name = "created_at_utc") val createdAtUtc: Long
)

@Entity(
    tableName = "postings",
    foreignKeys = [
        ForeignKey(
            entity = JournalEntity::class,
            parentColumns = ["id"],
            childColumns = ["journal_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspace_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = LedgerAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["ledger_account_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["journal_id"]),
        Index(value = ["workspace_id", "ledger_account_id"])
    ]
)
data class PostingEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "journal_id") val journalId: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "ledger_account_id") val ledgerAccountId: String,
    @ColumnInfo(name = "debit_minor") val debitMinor: Long,
    @ColumnInfo(name = "credit_minor") val creditMinor: Long
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspace_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["to_account_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = JournalEntity::class,
            parentColumns = ["id"],
            childColumns = ["journal_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["workspace_id", "occurred_at_utc"]),
        Index(value = ["account_id"]),
        Index(value = ["to_account_id"]),
        Index(value = ["category_id"]),
        Index(value = ["journal_id"]),
        Index(value = ["reference_tx_id"])
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    val type: String, // OPENING_BALANCE, INCOME, EXPENSE, TRANSFER, REFUND
    @ColumnInfo(name = "occurred_at_utc") val occurredAtUtc: Long,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "fee_minor") val feeMinor: Long = 0L,
    val currency: String = "IDR",
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "to_account_id") val toAccountId: String? = null,
    @ColumnInfo(name = "category_id") val categoryId: String? = null,
    @ColumnInfo(name = "journal_id") val journalId: String,
    @ColumnInfo(name = "reference_tx_id") val referenceTxId: String? = null,
    val source: String = "MANUAL",
    val note: String = "",
    val status: String = "ACTIVE", // ACTIVE, VOIDED
    @ColumnInfo(name = "revision_number") val revisionNumber: Int = 1,
    @ColumnInfo(name = "created_at_utc") val createdAtUtc: Long,
    @ColumnInfo(name = "updated_at_utc") val updatedAtUtc: Long
)

@Entity(
    tableName = "budgets",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspace_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["workspace_id", "year_month"], unique = true)
    ]
)
data class BudgetEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "year_month") val yearMonth: String, // YYYY-MM
    val version: Int = 1,
    @ColumnInfo(name = "created_at_utc") val createdAtUtc: Long
)

@Entity(
    tableName = "budget_lines",
    foreignKeys = [
        ForeignKey(
            entity = BudgetEntity::class,
            parentColumns = ["id"],
            childColumns = ["budget_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspace_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["budget_id", "category_id"], unique = true),
        Index(value = ["workspace_id"]),
        Index(value = ["category_id"])
    ]
)
data class BudgetLineEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "budget_id") val budgetId: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "category_id") val categoryId: String,
    @ColumnInfo(name = "limit_minor") val limitMinor: Long
)

@Entity(
    tableName = "audit_events",
    indices = [Index(value = ["workspace_id", "timestamp_utc"])]
)
data class AuditEventEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String?,
    @ColumnInfo(name = "entity_type") val entityType: String,
    @ColumnInfo(name = "entity_id") val entityId: String,
    val action: String,
    val summary: String,
    @ColumnInfo(name = "timestamp_utc") val timestampUtc: Long
)

@Entity(
    tableName = "backup_manifests",
    indices = [Index(value = ["created_at_utc"])]
)
data class BackupManifestEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "created_at_utc") val createdAtUtc: Long,
    @ColumnInfo(name = "schema_version") val schemaVersion: Int,
    @ColumnInfo(name = "checksum_sha256") val checksumSha256: String,
    @ColumnInfo(name = "destination_type") val destinationType: String, // LOCAL_SAF, PRE_RESTORE
    @ColumnInfo(name = "workspace_count") val workspaceCount: Int,
    @ColumnInfo(name = "transaction_count") val transactionCount: Int,
    val status: String
)
