package com.example.core.domain

import com.example.core.common.DateUtilsId
import com.example.core.database.PostingEntity
import com.example.core.database.TransactionEntity
import java.util.TimeZone

/**
 * Pure, deterministic double-entry accounting calculations derived exclusively from ledger postings.
 * Never relies on cached balance columns or floating-point math.
 */
object LedgerCalculator {

    fun computeAccountBalances(snapshot: WorkspaceSnapshot): List<AccountWithBalance> {
        val postingNetByLedgerId = mutableMapOf<String, Long>()
        for (posting in snapshot.postings) {
            if (posting.workspaceId != snapshot.workspace.id) continue
            val current = postingNetByLedgerId[posting.ledgerAccountId] ?: 0L
            // Asset accounts have natural DEBIT balance (debit - credit)
            val delta = Math.subtractExact(posting.debitMinor, posting.creditMinor)
            postingNetByLedgerId[posting.ledgerAccountId] = Math.addExact(current, delta)
        }
        val txCountByAccount = mutableMapOf<String, Int>()
        for (tx in snapshot.transactions) {
            if (tx.workspaceId != snapshot.workspace.id) continue
            txCountByAccount[tx.accountId] = (txCountByAccount[tx.accountId] ?: 0) + 1
            tx.toAccountId?.let { toId ->
                txCountByAccount[toId] = (txCountByAccount[toId] ?: 0) + 1
            }
        }
        return snapshot.accounts.map { account ->
            AccountWithBalance(
                account = account,
                balanceMinor = postingNetByLedgerId[account.ledgerAccountId] ?: 0L,
                transactionCount = txCountByAccount[account.id] ?: 0
            )
        }
    }

    /** Computes total balance across all accounts in the workspace from postings (ASSET debit - credit). */
    fun computeWorkspaceTotalBalance(snapshot: WorkspaceSnapshot): Long {
        val assetLedgerIds = snapshot.accounts.map { it.ledgerAccountId }.toSet()
        var total = 0L
        for (posting in snapshot.postings) {
            if (posting.workspaceId != snapshot.workspace.id) continue
            if (posting.ledgerAccountId in assetLedgerIds) {
                val delta = Math.subtractExact(posting.debitMinor, posting.creditMinor)
                total = Math.addExact(total, delta)
            }
        }
        return total
    }

    fun computeCashflowSummary(
        snapshot: WorkspaceSnapshot,
        timeZone: TimeZone = TimeZone.getDefault()
    ): CashflowSummary {
        val (startUtc, endUtc) = DateUtilsId.monthBoundsUtc(snapshot.yearMonth, timeZone)
        val categoriesById = snapshot.categories.associateBy { it.id }

        val periodTxs = snapshot.transactions.filter { tx ->
            tx.workspaceId == snapshot.workspace.id &&
                tx.status == TransactionStatus.ACTIVE.name &&
                tx.occurredAtUtc >= startUtc &&
                tx.occurredAtUtc < endUtc
        }

        var income = 0L
        var expense = 0L
        var feeExpense = 0L
        var refund = 0L
        var transferVolume = 0L

        val expenseByCat = mutableMapOf<String, Long>()
        val incomeByCat = mutableMapOf<String, Long>()

        for (tx in periodTxs) {
            when (TransactionType.fromCode(tx.type)) {
                TransactionType.INCOME -> {
                    income = Math.addExact(income, tx.amountMinor)
                    tx.categoryId?.let { catId ->
                        incomeByCat[catId] = Math.addExact(incomeByCat[catId] ?: 0L, tx.amountMinor)
                    }
                }
                TransactionType.EXPENSE -> {
                    expense = Math.addExact(expense, tx.amountMinor)
                    tx.categoryId?.let { catId ->
                        expenseByCat[catId] = Math.addExact(expenseByCat[catId] ?: 0L, tx.amountMinor)
                    }
                }
                TransactionType.REFUND -> {
                    refund = Math.addExact(refund, tx.amountMinor)
                    tx.categoryId?.let { catId ->
                        val updated = (expenseByCat[catId] ?: 0L) - tx.amountMinor
                        expenseByCat[catId] = updated
                    }
                }
                TransactionType.TRANSFER -> {
                    // Internal transfer is strictly EXCLUDED from income and expense!
                    transferVolume = Math.addExact(transferVolume, tx.amountMinor)
                    if (tx.feeMinor > 0L) {
                        feeExpense = Math.addExact(feeExpense, tx.feeMinor)
                    }
                }
                TransactionType.OPENING_BALANCE -> {
                    // Opening balance is equity, NOT income!
                }
            }
        }

        val netExpenseTotalForPct = expenseByCat.values.filter { it > 0L }.sum()
        val expenseBreakdown = expenseByCat.entries
            .mapNotNull { (catId, amount) ->
                val cat = categoriesById[catId] ?: return@mapNotNull null
                if (amount <= 0L) return@mapNotNull null
                val pct = if (netExpenseTotalForPct > 0L) amount.toFloat() / netExpenseTotalForPct.toFloat() else 0f
                CategoryBreakdown(cat, amount, pct)
            }
            .sortedByDescending { it.totalMinor }

        val incomeBreakdown = incomeByCat.entries
            .mapNotNull { (catId, amount) ->
                val cat = categoriesById[catId] ?: return@mapNotNull null
                if (amount <= 0L) return@mapNotNull null
                val pct = if (income > 0L) amount.toFloat() / income.toFloat() else 0f
                CategoryBreakdown(cat, amount, pct)
            }
            .sortedByDescending { it.totalMinor }

        val budgetComparisons = snapshot.budgetLimitsByCategory.entries
            .mapNotNull { (catId, limit) ->
                val cat = categoriesById[catId] ?: return@mapNotNull null
                if (limit <= 0L) return@mapNotNull null
                val actual = (expenseByCat[catId] ?: 0L).coerceAtLeast(0L)
                BudgetComparison(cat, limit, actual)
            }
            .sortedByDescending { it.ratio }

        var totalDebit = 0L
        var totalCredit = 0L
        for (posting in snapshot.postings) {
            if (posting.workspaceId != snapshot.workspace.id) continue
            totalDebit = Math.addExact(totalDebit, posting.debitMinor)
            totalCredit = Math.addExact(totalCredit, posting.creditMinor)
        }

        return CashflowSummary(
            yearMonth = snapshot.yearMonth,
            totalBalanceMinor = computeWorkspaceTotalBalance(snapshot),
            incomeMinor = income,
            expenseMinor = expense,
            feeExpenseMinor = feeExpense,
            refundMinor = refund,
            transferVolumeMinor = transferVolume,
            totalDebitMinor = totalDebit,
            totalCreditMinor = totalCredit,
            expenseBreakdown = expenseBreakdown,
            incomeBreakdown = incomeBreakdown,
            budgetComparisons = budgetComparisons
        )
    }

    /** Verifies every journal in the list satisfies SUM(debit) == SUM(credit) > 0 and non-negative lines. */
    fun verifyPostingsBalanced(postings: List<PostingEntity>): Boolean {
        if (postings.isEmpty()) return true
        val byJournal = postings.groupBy { it.journalId }
        return byJournal.values.all { lines ->
            if (lines.any { it.debitMinor < 0L || it.creditMinor < 0L || (it.debitMinor > 0L && it.creditMinor > 0L) }) {
                return@all false
            }
            var d = 0L
            var c = 0L
            for (l in lines) {
                d = Math.addExact(d, l.debitMinor)
                c = Math.addExact(c, l.creditMinor)
            }
            d == c && d > 0L
        }
    }

    fun buildJournalAuditViews(
        tx: TransactionEntity,
        snapshot: WorkspaceSnapshot
    ): List<JournalAuditView> {
        val ledgerById = snapshot.ledgerAccounts.associateBy { it.id }
        val journals = snapshot.journals
            .filter { it.txId == tx.id }
            .sortedBy { it.createdAtUtc }
        return journals.map { journal ->
            val lines = snapshot.postings
                .filter { it.journalId == journal.id }
                .map { p ->
                    val acct = ledgerById[p.ledgerAccountId]
                    JournalEntryLine(
                        ledgerAccountName = acct?.name ?: "Akun Tidak Dikenal",
                        ledgerAccountCode = acct?.code ?: "-",
                        debitMinor = p.debitMinor,
                        creditMinor = p.creditMinor
                    )
                }
            JournalAuditView(journal, lines)
        }
    }
}
