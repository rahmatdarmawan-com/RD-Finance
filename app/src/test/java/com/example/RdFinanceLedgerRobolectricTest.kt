package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.DateUtilsId
import com.example.core.database.RdFinanceDatabase
import com.example.core.domain.AccountKind
import com.example.core.domain.CategoryType
import com.example.core.domain.DomainResult
import com.example.core.domain.LedgerCalculator
import com.example.core.domain.RdFinanceRepository
import com.example.core.domain.TransactionType
import com.example.core.domain.WorkspaceType
import com.example.core.export.LocalBackupManager
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RdFinanceLedgerRobolectricTest {

    private lateinit var db: RdFinanceDatabase
    private lateinit var repo: RdFinanceRepository
    private lateinit var backupManager: LocalBackupManager

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = RdFinanceDatabase.buildInMemoryForTests(context)
        repo = RdFinanceRepository(db)
        backupManager = LocalBackupManager(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `database starts completely empty with no seeded demo data`() = runTest {
        assertTrue(db.workspaceDao().getAll().isEmpty())
        assertTrue(db.accountDao().getAll().isEmpty())
        assertTrue(db.transactionDao().getAll().isEmpty())
        assertTrue(db.ledgerDao().getAllPostings().isEmpty())
    }

    @Test
    fun `workspace isolation blocks cross-workspace transfer and isolates balances`() = runTest {
        val ym = DateUtilsId.currentYearMonth()
        val wsPersonal = (repo.createWorkspace("Pribadi", WorkspaceType.PERSONAL) as DomainResult.Success).data
        val wsBusiness = (repo.createWorkspace("Bisnis", WorkspaceType.BUSINESS) as DomainResult.Success).data

        val accA = (repo.createAccount(wsPersonal.id, "Bank A", AccountKind.BANK, openingBalanceMinor = 500_000L) as DomainResult.Success).data
        val accB = (repo.createAccount(wsPersonal.id, "Bank B", AccountKind.BANK, openingBalanceMinor = 0L) as DomainResult.Success).data
        val accBiz = (repo.createAccount(wsBusiness.id, "Kas Usaha", AccountKind.CASH, openingBalanceMinor = 2_000_000L) as DomainResult.Success).data

        // Cross-workspace transfer MUST fail
        val crossResult = repo.recordTransaction(
            workspaceId = wsPersonal.id,
            type = TransactionType.TRANSFER,
            amountMinor = 100_000L,
            accountId = accA.id,
            toAccountId = accBiz.id,
            categoryId = null,
            note = "Harus diblokir"
        )
        assertTrue(crossResult is DomainResult.Error)

        // Same-workspace transfer with separate fee Rp2.500
        val transferResult = repo.recordTransaction(
            workspaceId = wsPersonal.id,
            type = TransactionType.TRANSFER,
            amountMinor = 200_000L,
            feeMinor = 2_500L,
            accountId = accA.id,
            toAccountId = accB.id,
            categoryId = null,
            note = "Transfer internal"
        )
        assertTrue(transferResult is DomainResult.Success)

        val snapP = repo.getWorkspaceSnapshotOnce(wsPersonal.id, ym)!!
        val snapB = repo.getWorkspaceSnapshotOnce(wsBusiness.id, ym)!!
        val sumP = LedgerCalculator.computeCashflowSummary(snapP)
        val sumB = LedgerCalculator.computeCashflowSummary(snapB)

        // Opening balance 500k is NOT income; fee 2.5k reduces total to 497.5k
        assertEquals(0L, sumP.incomeMinor)
        assertEquals(2_500L, sumP.feeExpenseMinor)
        assertEquals(497_500L, sumP.totalBalanceMinor)
        assertEquals(2_000_000L, sumB.totalBalanceMinor)
        assertTrue(repo.verifyAllWorkspacesBalanced())
    }

    @Test
    fun `edit and void use immutable reversal journals and account deletion is blocked`() = runTest {
        val ym = DateUtilsId.currentYearMonth()
        val ws = (repo.createWorkspace("Pribadi", WorkspaceType.PERSONAL) as DomainResult.Success).data
        val acc = (repo.createAccount(ws.id, "Dompet", AccountKind.CASH) as DomainResult.Success).data
        val incCat = (repo.createCategory(ws.id, "Gaji Tes", CategoryType.INCOME) as DomainResult.Success).data
        val expCat = (repo.createCategory(ws.id, "Makan Tes", CategoryType.EXPENSE) as DomainResult.Success).data

        val income = (repo.recordTransaction(ws.id, TransactionType.INCOME, 1_000_000L, 0L, acc.id, null, incCat.id, note = "Gaji") as DomainResult.Success).data
        val expense = (repo.recordTransaction(ws.id, TransactionType.EXPENSE, 150_000L, 0L, acc.id, null, expCat.id, note = "Makan") as DomainResult.Success).data

        // Edit expense from 150k -> 100k
        val edited = (repo.editTransaction(expense.id, 100_000L, 0L, acc.id, null, expCat.id, expense.occurredAtUtc, "Makan revisi") as DomainResult.Success).data
        assertEquals(2, edited.revisionNumber)

        var snap = repo.getWorkspaceSnapshotOnce(ws.id, ym)!!
        assertEquals(900_000L, LedgerCalculator.computeWorkspaceTotalBalance(snap))
        assertTrue(repo.verifyAllWorkspacesBalanced())

        // Void expense -> back to 1,000,000
        assertTrue(repo.voidTransaction(expense.id) is DomainResult.Success)
        snap = repo.getWorkspaceSnapshotOnce(ws.id, ym)!!
        assertEquals(1_000_000L, LedgerCalculator.computeWorkspaceTotalBalance(snap))
        assertTrue(repo.verifyAllWorkspacesBalanced())

        // Refund test on fresh expense
        val exp2 = (repo.recordTransaction(ws.id, TransactionType.EXPENSE, 80_000L, 0L, acc.id, null, expCat.id, note = "Belanja") as DomainResult.Success).data
        assertTrue(repo.recordTransaction(ws.id, TransactionType.REFUND, 30_000L, 0L, acc.id, null, expCat.id, note = "Refund", referenceTxId = exp2.id) is DomainResult.Success)
        snap = repo.getWorkspaceSnapshotOnce(ws.id, ym)!!
        val summary = LedgerCalculator.computeCashflowSummary(snap)
        assertEquals(950_000L, summary.totalBalanceMinor)
        assertEquals(50_000L, summary.netExpenseMinor)
        assertEquals(1_000_000L, summary.incomeMinor) // refund did NOT inflate income

        // Account with history CANNOT be deleted
        val deleteAttempt = repo.deleteAccountIfUnused(acc.id)
        assertTrue(deleteAttempt is DomainResult.Error)
        assertNotNull(income.id)
    }

    @Test
    fun `encrypted backup restores atomically after wipe and rejects wrong passphrase`() = runTest {
        val ym = DateUtilsId.currentYearMonth()
        val ws = (repo.createWorkspace("Keluarga", WorkspaceType.FAMILY) as DomainResult.Success).data
        val acc = (repo.createAccount(ws.id, "Tabungan", AccountKind.BANK, 1_500_000L) as DomainResult.Success).data
        val expCat = (repo.createCategory(ws.id, "Listrik", CategoryType.EXPENSE) as DomainResult.Success).data
        repo.recordTransaction(ws.id, TransactionType.EXPENSE, 250_000L, 0L, acc.id, null, expCat.id, note = "Token listrik")

        val backup = backupManager.createEncryptedBackup("SandiBackupAman123!", iterations = 15_000)

        // Wrong passphrase must fail cleanly
        assertTrue(backupManager.decryptAndVerifyBackup(backup.encryptedBytes, "SalahSandi123").isFailure)

        // Simulate reinstall / full wipe
        repo.wipeAllLocalData()
        assertTrue(db.workspaceDao().getAll().isEmpty())

        // Decrypt, verify preview, and restore atomically
        val preview = backupManager.decryptAndVerifyBackup(backup.encryptedBytes, "SandiBackupAman123!").getOrThrow()
        assertTrue(preview.ledgerBalanced)
        assertEquals(1, preview.workspaceCount)
        assertEquals(1, preview.accountCount)
        assertEquals(2, preview.transactionCount) // opening balance + expense

        val restoredWsId = backupManager.restoreReplaceAtomically(preview).getOrThrow()
        assertEquals(ws.id, restoredWsId)

        val restoredSnap = repo.getWorkspaceSnapshotOnce(ws.id, ym)!!
        assertEquals(1_250_000L, LedgerCalculator.computeWorkspaceTotalBalance(restoredSnap))
        assertTrue(repo.verifyAllWorkspacesBalanced())
    }

    @Test
    fun `about branding strings and portrait drawable match blueprint`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("RD Finance", ctx.getString(R.string.app_name))
        assertEquals("Rahmat Darmawan, M.Ak., CMM.", ctx.getString(R.string.about_developer_name))
        assertEquals("Make sense of money.", ctx.getString(R.string.app_tagline))
        val resId = ctx.resources.getIdentifier("developer_portrait", "drawable", ctx.packageName)
        assertFalse("developer_portrait drawable must exist", resId == 0)
    }

    @Test
    fun `ai payload redactor excludes account names workspace names and transaction notes`() = runTest {
        val ym = DateUtilsId.currentYearMonth()
        val ws = (repo.createWorkspace("Pribadi Rahasia", WorkspaceType.PERSONAL) as DomainResult.Success).data
        val acc = (repo.createAccount(ws.id, "BCA 1234567890", AccountKind.BANK, 200_000L) as DomainResult.Success).data
        val expCat = (repo.createCategory(ws.id, "Makan", CategoryType.EXPENSE) as DomainResult.Success).data
        repo.recordTransaction(ws.id, TransactionType.EXPENSE, 50_000L, 0L, acc.id, null, expCat.id, note = "NomorRekRahasia9988")

        val snap = repo.getWorkspaceSnapshotOnce(ws.id, ym)!!
        val redacted = com.example.core.ai.RdAiPayloadRedactor.buildRedactedSummaryJson(snap, ym)
        assertFalse(redacted.contains("BCA 1234567890"))
        assertFalse(redacted.contains("NomorRekRahasia9988"))
        assertFalse(redacted.contains("Pribadi Rahasia"))
        assertTrue(redacted.contains("\"pengeluaran_idr\": 50000"))
        assertTrue(redacted.contains("\"total_saldo_idr\": 150000"))
    }

    @Test
    fun `ai draft parser accepts valid raw json and rejects markdown fences or non-positive amounts`() {
        val validJson = """
            {"summary":"2 transaksi terdeteksi","drafts":[
                {"type":"EXPENSE","amountMinor":100000,"note":"Bensin","categoryHint":"Transportasi"},
                {"type":"EXPENSE","amountMinor":0,"note":"Kosong","categoryHint":"Lainnya"},
                {"type":"INCOME","amountMinor":5000000,"note":"Gaji","categoryHint":"Gaji"}
            ],"warnings":["Tanggal diasumsikan hari ini"]}
        """.trimIndent()
        val parsed = com.example.core.ai.RdAiDraftParser.parseRawJson(validJson).getOrThrow()
        assertEquals(2, parsed.drafts.size)
        assertEquals(100_000L, parsed.drafts[0].amountMinor)
        assertEquals(TransactionType.INCOME, parsed.drafts[1].type)
        assertEquals(1, parsed.warnings.size)

        val fenced = "```json\n$validJson\n```"
        assertTrue(com.example.core.ai.RdAiDraftParser.parseRawJson(fenced).isFailure)
    }

    @Test
    fun `receipt image scaler preserves aspect ratio and parser keeps merchant fallback`() {
        val (w1, h1) = com.example.core.ai.ReceiptImageMath.computeScaledSize(4000, 2000, 1280)
        assertEquals(1280, w1)
        assertEquals(640, h1)

        val (w2, h2) = com.example.core.ai.ReceiptImageMath.computeScaledSize(800, 600, 1280)
        assertEquals(800, w2)
        assertEquals(600, h2)

        val receiptJson = """
            {"summary":"Struk SPBU terbaca","merchant":"Pertamina SPBU 31","drafts":[
                {"type":"EXPENSE","amountMinor":100000,"note":"","categoryHint":"Transportasi"}
            ]}
        """.trimIndent()
        val parsed = com.example.core.ai.RdAiDraftParser.parseRawJson(receiptJson).getOrThrow()
        assertEquals("Pertamina SPBU 31", parsed.merchant)
        assertEquals("Pertamina SPBU 31", parsed.drafts[0].note)
    }
}
