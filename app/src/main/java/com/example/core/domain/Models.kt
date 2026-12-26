package com.example.core.domain

import com.example.core.database.AccountEntity
import com.example.core.database.CategoryEntity
import com.example.core.database.JournalEntity
import com.example.core.database.LedgerAccountEntity
import com.example.core.database.PostingEntity
import com.example.core.database.TransactionEntity
import com.example.core.database.WorkspaceEntity

enum class WorkspaceType(val labelId: String, val shortDescId: String) {
    PERSONAL("Pribadi", "Jajan harian, nabung, dan budget bulananmu."),
    FAMILY("Keluarga", "Kebutuhan rumah tangga dan belanja bareng."),
    ORGANIZATION("Organisasi", "Kas komunitas, event, atau kepanitiaan."),
    BUSINESS("Bisnis", "Arus kas usaha, terpisah dari uang pribadi."),
    PROJECT("Proyek", "Pantau budget dan RAB tiap proyek kamu.");

    companion object {
        fun fromCode(code: String): WorkspaceType =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: PERSONAL
    }
}

enum class AccountKind(val labelId: String) {
    CASH("Tunai"),
    BANK("Bank"),
    EWALLET("E-Wallet"),
    INVESTMENT("Aset Investasi");

    companion object {
        fun fromCode(code: String): AccountKind =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: BANK
    }
}

enum class CategoryType(val labelId: String) {
    INCOME("Pemasukan"),
    EXPENSE("Pengeluaran");

    companion object {
        fun fromCode(code: String): CategoryType =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: EXPENSE
    }
}

enum class TransactionType(val labelId: String) {
    OPENING_BALANCE("Saldo Awal"),
    INCOME("Pemasukan"),
    EXPENSE("Pengeluaran"),
    TRANSFER("Transfer Internal"),
    REFUND("Refund");

    companion object {
        fun fromCode(code: String): TransactionType =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: EXPENSE
    }
}

enum class TransactionStatus(val labelId: String) {
    ACTIVE("Aktif"),
    VOIDED("Dibatalkan");

    companion object {
        fun fromCode(code: String): TransactionStatus =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: ACTIVE
    }
}

object LedgerRoles {
    const val OPENING_EQUITY = "OPENING_EQUITY"
    const val TRANSFER_FEE_EXPENSE = "TRANSFER_FEE_EXPENSE"
}

data class AccountWithBalance(
    val account: AccountEntity,
    val balanceMinor: Long,
    val transactionCount: Int
)

data class CategoryBreakdown(
    val category: CategoryEntity,
    val totalMinor: Long,
    val percentage: Float
)

data class BudgetComparison(
    val category: CategoryEntity,
    val limitMinor: Long,
    val actualMinor: Long
) {
    val remainingMinor: Long get() = limitMinor - actualMinor
    val ratio: Float get() = if (limitMinor > 0L) (actualMinor.toFloat() / limitMinor.toFloat()).coerceAtLeast(0f) else 0f
    val status: BudgetStatus
        get() = when {
            limitMinor <= 0L -> BudgetStatus.UNSET
            actualMinor > limitMinor -> BudgetStatus.OVER
            actualMinor.toDouble() / limitMinor.toDouble() >= 0.8 -> BudgetStatus.WARNING
            else -> BudgetStatus.SAFE
        }
}

enum class BudgetStatus(val labelId: String) {
    UNSET("Belum Diatur"),
    SAFE("Terkendali"),
    WARNING("Mendekati Batas"),
    OVER("Melebihi Batas")
}

data class JournalEntryLine(
    val ledgerAccountName: String,
    val ledgerAccountCode: String,
    val debitMinor: Long,
    val creditMinor: Long
)

data class JournalAuditView(
    val journal: JournalEntity,
    val lines: List<JournalEntryLine>
) {
    val totalDebit: Long get() = lines.sumOf { it.debitMinor }
    val totalCredit: Long get() = lines.sumOf { it.creditMinor }
    val isBalanced: Boolean get() = totalDebit == totalCredit && totalDebit > 0L
}

data class CashflowSummary(
    val yearMonth: String,
    val totalBalanceMinor: Long,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val feeExpenseMinor: Long,
    val refundMinor: Long,
    val transferVolumeMinor: Long,
    val totalDebitMinor: Long,
    val totalCreditMinor: Long,
    val expenseBreakdown: List<CategoryBreakdown>,
    val incomeBreakdown: List<CategoryBreakdown>,
    val budgetComparisons: List<BudgetComparison>
) {
    val totalOutflowMinor: Long get() = expenseMinor + feeExpenseMinor
    val netExpenseMinor: Long get() = (totalOutflowMinor - refundMinor).coerceAtLeast(0L)
    val surplusMinor: Long get() = incomeMinor - (totalOutflowMinor - refundMinor)
    val isLedgerBalanced: Boolean get() = totalDebitMinor == totalCreditMinor
}

data class CategorySeed(
    val name: String,
    val type: CategoryType,
    val iconKey: String,
    val colorHex: String
)

object DefaultCategorySeeds {
    fun forWorkspaceType(type: WorkspaceType): List<CategorySeed> {
        return when (type) {
            WorkspaceType.BUSINESS -> listOf(
                CategorySeed("Penjualan", CategoryType.INCOME, "storefront", "#08794E"),
                CategorySeed("Pendapatan Lain", CategoryType.INCOME, "trending_up", "#174E38"),
                CategorySeed("Belanja Stok / Bahan", CategoryType.EXPENSE, "inventory", "#8B5908"),
                CategorySeed("Operasional", CategoryType.EXPENSE, "settings", "#B9273C"),
                CategorySeed("Transport & Ongkir", CategoryType.EXPENSE, "local_shipping", "#172E25"),
                CategorySeed("Promosi", CategoryType.EXPENSE, "campaign", "#7CAE88")
            )
            WorkspaceType.ORGANIZATION -> listOf(
                CategorySeed("Iuran / Donasi", CategoryType.INCOME, "volunteer_activism", "#08794E"),
                CategorySeed("Dana Kegiatan", CategoryType.INCOME, "savings", "#174E38"),
                CategorySeed("Konsumsi Acara", CategoryType.EXPENSE, "restaurant", "#8B5908"),
                CategorySeed("Perlengkapan", CategoryType.EXPENSE, "inventory", "#172E25"),
                CategorySeed("Transportasi", CategoryType.EXPENSE, "directions_car", "#B9273C")
            )
            WorkspaceType.PROJECT -> listOf(
                CategorySeed("Pencairan Dana", CategoryType.INCOME, "account_balance", "#08794E"),
                CategorySeed("Material / Bahan", CategoryType.EXPENSE, "construction", "#8B5908"),
                CategorySeed("Jasa / Tenaga", CategoryType.EXPENSE, "group", "#172E25"),
                CategorySeed("Logistik & Perjalanan", CategoryType.EXPENSE, "local_shipping", "#B9273C")
            )
            WorkspaceType.FAMILY -> listOf(
                CategorySeed("Gaji / Nafkah", CategoryType.INCOME, "payments", "#08794E"),
                CategorySeed("Pendapatan Tambahan", CategoryType.INCOME, "trending_up", "#174E38"),
                CategorySeed("Belanja Rumah Tangga", CategoryType.EXPENSE, "shopping_cart", "#8B5908"),
                CategorySeed("Tagihan & Utilitas", CategoryType.EXPENSE, "receipt_long", "#B9273C"),
                CategorySeed("Pendidikan Anak", CategoryType.EXPENSE, "school", "#172E25"),
                CategorySeed("Kesehatan", CategoryType.EXPENSE, "medical_services", "#0E3226"),
                CategorySeed("Transportasi", CategoryType.EXPENSE, "directions_car", "#7CAE88")
            )
            WorkspaceType.PERSONAL -> listOf(
                CategorySeed("Gaji", CategoryType.INCOME, "payments", "#08794E"),
                CategorySeed("Bonus / Proyek", CategoryType.INCOME, "trending_up", "#174E38"),
                CategorySeed("Makan & Minum", CategoryType.EXPENSE, "restaurant", "#8B5908"),
                CategorySeed("Transportasi", CategoryType.EXPENSE, "directions_car", "#172E25"),
                CategorySeed("Belanja Harian", CategoryType.EXPENSE, "shopping_bag", "#B9273C"),
                CategorySeed("Tagihan & Pulsa", CategoryType.EXPENSE, "receipt_long", "#0E3226"),
                CategorySeed("Hiburan", CategoryType.EXPENSE, "celebration", "#7CAE88"),
                CategorySeed("Kesehatan", CategoryType.EXPENSE, "medical_services", "#174E38")
            )
        }
    }
}

/** Snapshot of all workspace records used by the UI and exported to XLSX / Backup. */
data class WorkspaceSnapshot(
    val workspace: WorkspaceEntity,
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val ledgerAccounts: List<LedgerAccountEntity>,
    val journals: List<JournalEntity>,
    val postings: List<PostingEntity>,
    val transactions: List<TransactionEntity>,
    val budgetLimitsByCategory: Map<String, Long>,
    val yearMonth: String
)

/**
 * Isolated IN-MEMORY demo data shown ONLY when the user explicitly opts into "Lihat Pratinjau Demo Terisolasi".
 * NEVER written into the real encrypted SQLite database.
 */
object DemoIsolatedData {
    fun buildSampleSnapshot(yearMonth: String): WorkspaceSnapshot {
        val now = System.currentTimeMillis()
        val wsId = "demo-workspace-isolated"
        val ws = WorkspaceEntity(
            id = wsId,
            type = WorkspaceType.PERSONAL.name,
            name = "Demo Pribadi (Sementara)",
            currency = "IDR",
            createdAtUtc = now
        )
        val lEq = LedgerAccountEntity("demo-l-eq", wsId, "3000", "Ekuitas Saldo Awal", "EQUITY", LedgerRoles.OPENING_EQUITY)
        val lFee = LedgerAccountEntity("demo-l-fee", wsId, "5900", "Biaya Transfer", "EXPENSE", LedgerRoles.TRANSFER_FEE_EXPENSE)
        val lBankA = LedgerAccountEntity("demo-l-a", wsId, "1001", "Bank Utama", "ASSET")
        val lBankB = LedgerAccountEntity("demo-l-b", wsId, "1002", "Dompet Digital", "ASSET")
        val lGaji = LedgerAccountEntity("demo-l-inc", wsId, "4001", "Gaji", "INCOME")
        val lMakan = LedgerAccountEntity("demo-l-eat", wsId, "5001", "Makan & Minum", "EXPENSE")

        val accA = AccountEntity("demo-acc-a", wsId, "Bank Utama", AccountKind.BANK.name, "IDR", lBankA.id, now)
        val accB = AccountEntity("demo-acc-b", wsId, "Dompet Digital", AccountKind.EWALLET.name, "IDR", lBankB.id, now)
        val catGaji = CategoryEntity("demo-cat-inc", wsId, "Gaji", CategoryType.INCOME.name, "payments", "#08794E", lGaji.id)
        val catMakan = CategoryEntity("demo-cat-eat", wsId, "Makan & Minum", CategoryType.EXPENSE.name, "restaurant", "#8B5908", lMakan.id)

        val j1 = JournalEntity("demo-j1", wsId, "demo-t1", now - 86_400_000L * 2, "Pemasukan Gaji (Demo)", "POSTED", null, now)
        val j2 = JournalEntity("demo-j2", wsId, "demo-t2", now - 86_400_000L, "Makan siang (Demo)", "POSTED", null, now)
        val j3 = JournalEntity("demo-j3", wsId, "demo-t3", now - 3_600_000L, "Top up Dompet Digital (Demo)", "POSTED", null, now)

        val postings = listOf(
            PostingEntity("demo-p1a", j1.id, wsId, lBankA.id, 1_000_000L, 0L),
            PostingEntity("demo-p1b", j1.id, wsId, lGaji.id, 0L, 1_000_000L),
            PostingEntity("demo-p2a", j2.id, wsId, lMakan.id, 150_000L, 0L),
            PostingEntity("demo-p2b", j2.id, wsId, lBankA.id, 0L, 150_000L),
            PostingEntity("demo-p3a", j3.id, wsId, lBankB.id, 200_000L, 0L),
            PostingEntity("demo-p3b", j3.id, wsId, lBankA.id, 0L, 200_000L)
        )

        val txs = listOf(
            TransactionEntity("demo-t3", wsId, TransactionType.TRANSFER.name, now - 3_600_000L, 200_000L, 0L, "IDR", accA.id, accB.id, null, j3.id, null, "DEMO", "Isi saldo harian", "ACTIVE", 1, now, now),
            TransactionEntity("demo-t2", wsId, TransactionType.EXPENSE.name, now - 86_400_000L, 150_000L, 0L, "IDR", accA.id, null, catMakan.id, j2.id, null, "DEMO", "Makan bersama", "ACTIVE", 1, now, now),
            TransactionEntity("demo-t1", wsId, TransactionType.INCOME.name, now - 86_400_000L * 2, 1_000_000L, 0L, "IDR", accA.id, null, catGaji.id, j1.id, null, "DEMO", "Contoh pemasukan", "ACTIVE", 1, now, now)
        )

        return WorkspaceSnapshot(
            workspace = ws,
            accounts = listOf(accA, accB),
            categories = listOf(catGaji, catMakan),
            ledgerAccounts = listOf(lEq, lFee, lBankA, lBankB, lGaji, lMakan),
            journals = listOf(j1, j2, j3),
            postings = postings,
            transactions = txs,
            budgetLimitsByCategory = mapOf(catMakan.id to 500_000L),
            yearMonth = yearMonth
        )
    }
}
