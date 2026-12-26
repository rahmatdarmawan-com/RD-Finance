package com.example

import com.example.core.common.CurrencyFormatter
import com.example.core.common.DateUtilsId
import com.example.core.database.AccountEntity
import com.example.core.database.CategoryEntity
import com.example.core.database.JournalEntity
import com.example.core.database.LedgerAccountEntity
import com.example.core.database.PostingEntity
import com.example.core.database.TransactionEntity
import com.example.core.database.WorkspaceEntity
import com.example.core.domain.AccountKind
import com.example.core.domain.CategoryType
import com.example.core.domain.LedgerCalculator
import com.example.core.domain.LedgerRoles
import com.example.core.domain.TransactionType
import com.example.core.domain.WorkspaceSnapshot
import com.example.core.domain.WorkspaceType
import com.example.core.export.XlsxExporter
import com.example.core.security.BackupCrypto
import com.example.core.security.PinHasher
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.TimeZone
import java.util.zip.ZipInputStream

class RdFinanceUnitTest {

    @Test
    fun `currency formatter formats integer rupiah and guards overflow`() {
        assertEquals("Rp1.000.000", CurrencyFormatter.formatIdr(1_000_000L))
        assertEquals("-Rp150.000", CurrencyFormatter.formatIdr(-150_000L))
        assertEquals("Rp ••••••", CurrencyFormatter.formatIdr(850_000L, hidden = true))
        assertEquals(1_000_000L, CurrencyFormatter.parseIdrInput("Rp 1.000.000"))
        assertNull(CurrencyFormatter.parseIdrInput("0", requirePositive = true))
        assertEquals(0L, CurrencyFormatter.parseIdrInput("0", requirePositive = false))
        assertNull(CurrencyFormatter.parseIdrInput("99999999999999999999"))
    }

    @Test
    fun `blueprint acceptance test - income 1M expense 150k transfer 200k equals 850k total`() {
        val tz = TimeZone.getTimeZone("Asia/Jakarta")
        val ym = "2026-12"
        val (startUtc, _) = DateUtilsId.monthBoundsUtc(ym, tz)
        val ws = WorkspaceEntity("ws1", WorkspaceType.PERSONAL.name, "Pribadi", "IDR", startUtc)
        val lEq = LedgerAccountEntity("leq", "ws1", "3000", "Ekuitas", "EQUITY", LedgerRoles.OPENING_EQUITY)
        val lA = LedgerAccountEntity("la", "ws1", "1001", "Bank A", "ASSET")
        val lB = LedgerAccountEntity("lb", "ws1", "1002", "Bank B", "ASSET")
        val lInc = LedgerAccountEntity("li", "ws1", "4001", "Gaji", "INCOME")
        val lExp = LedgerAccountEntity("le", "ws1", "5001", "Makan", "EXPENSE")

        val accA = AccountEntity("a", "ws1", "Bank A", AccountKind.BANK.name, "IDR", "la", startUtc)
        val accB = AccountEntity("b", "ws1", "Bank B", AccountKind.BANK.name, "IDR", "lb", startUtc)
        val catInc = CategoryEntity("ci", "ws1", "Gaji", CategoryType.INCOME.name, "payments", "#08794E", "li")
        val catExp = CategoryEntity("ce", "ws1", "Makan", CategoryType.EXPENSE.name, "restaurant", "#8B5908", "le")

        val j1 = JournalEntity("j1", "ws1", "t1", startUtc + 1000, "Gaji", "POSTED", null, startUtc)
        val j2 = JournalEntity("j2", "ws1", "t2", startUtc + 2000, "Makan", "POSTED", null, startUtc)
        val j3 = JournalEntity("j3", "ws1", "t3", startUtc + 3000, "Transfer", "POSTED", null, startUtc)

        val postings = listOf(
            // Income 1,000,000 into Bank A
            PostingEntity("p1", "j1", "ws1", "la", 1_000_000L, 0L),
            PostingEntity("p2", "j1", "ws1", "li", 0L, 1_000_000L),
            // Expense 150,000 from Bank A
            PostingEntity("p3", "j2", "ws1", "le", 150_000L, 0L),
            PostingEntity("p4", "j2", "ws1", "la", 0L, 150_000L),
            // Transfer 200,000 Bank A -> Bank B
            PostingEntity("p5", "j3", "ws1", "lb", 200_000L, 0L),
            PostingEntity("p6", "j3", "ws1", "la", 0L, 200_000L)
        )
        assertTrue(LedgerCalculator.verifyPostingsBalanced(postings))

        val txs = listOf(
            TransactionEntity("t1", "ws1", TransactionType.INCOME.name, startUtc + 1000, 1_000_000L, 0L, "IDR", "a", null, "ci", "j1", null, "MANUAL", "Gaji", "ACTIVE", 1, startUtc, startUtc),
            TransactionEntity("t2", "ws1", TransactionType.EXPENSE.name, startUtc + 2000, 150_000L, 0L, "IDR", "a", null, "ce", "j2", null, "MANUAL", "=SUM(1,2)", "ACTIVE", 1, startUtc, startUtc),
            TransactionEntity("t3", "ws1", TransactionType.TRANSFER.name, startUtc + 3000, 200_000L, 0L, "IDR", "a", "b", null, "j3", null, "MANUAL", "Pindah dana", "ACTIVE", 1, startUtc, startUtc)
        )

        val snapshot = WorkspaceSnapshot(ws, listOf(accA, accB), listOf(catInc, catExp), listOf(lEq, lA, lB, lInc, lExp), listOf(j1, j2, j3), postings, txs, mapOf("ce" to 500_000L), ym)
        val summary = LedgerCalculator.computeCashflowSummary(snapshot, tz)
        val balances = LedgerCalculator.computeAccountBalances(snapshot).associateBy { it.account.id }

        assertEquals(850_000L, summary.totalBalanceMinor)
        assertEquals(650_000L, balances["a"]?.balanceMinor)
        assertEquals(200_000L, balances["b"]?.balanceMinor)
        assertEquals(1_000_000L, summary.incomeMinor)
        assertEquals(150_000L, summary.expenseMinor)
        assertEquals(850_000L, summary.surplusMinor)
        assertEquals(200_000L, summary.transferVolumeMinor)
        assertTrue(summary.isLedgerBalanced)

        // Verify XLSX contains 4 real sheets and protects formula injection in note "=SUM(1,2)"
        val xlsxBytes = XlsxExporter.generateBytes(snapshot, tz)
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                entries[e.name] = String(zis.readBytes(), Charsets.UTF_8)
                zis.closeEntry()
                e = zis.nextEntry
            }
        }
        assertNotNull(entries["xl/worksheets/sheet1.xml"])
        assertNotNull(entries["xl/worksheets/sheet2.xml"])
        assertNotNull(entries["xl/worksheets/sheet3.xml"])
        assertNotNull(entries["xl/worksheets/sheet4.xml"])
        assertTrue(entries["xl/worksheets/sheet1.xml"]!!.contains("850000"))
        assertTrue(entries["xl/worksheets/sheet2.xml"]!!.contains("&apos;=SUM(1,2)"))
    }

    @Test
    fun `xlsx formula injection sanitizer prefixes dangerous leading characters`() {
        assertEquals("'=1+1", XlsxExporter.sanitizeSpreadsheetText("=1+1"))
        assertEquals("'+cmd", XlsxExporter.sanitizeSpreadsheetText("+cmd"))
        assertEquals("'-100", XlsxExporter.sanitizeSpreadsheetText("-100"))
        assertEquals("'@SUM(A1)", XlsxExporter.sanitizeSpreadsheetText("@SUM(A1)"))
        assertEquals("Belanja normal", XlsxExporter.sanitizeSpreadsheetText("Belanja normal"))
    }

    @Test
    fun `backup crypto AES-256-GCM round-trip and tamper detection`() {
        val secretPayload = "RD Finance ledger snapshot 123456".toByteArray(Charsets.UTF_8)
        val encrypted = BackupCrypto.encrypt(secretPayload, "KunciRahasia2026!", iterations = 15_000)

        // Round trip works
        val decrypted = BackupCrypto.decrypt(encrypted, "KunciRahasia2026!")
        assertArrayEquals(secretPayload, decrypted)

        // Wrong passphrase throws
        val wrong = runCatching { BackupCrypto.decrypt(encrypted, "SalahPassword99") }
        assertTrue(wrong.isFailure)

        // Tampered header/ciphertext throws
        val tampered = encrypted.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 0xFF).toByte() }
        val tamperResult = runCatching { BackupCrypto.decrypt(tampered, "KunciRahasia2026!") }
        assertTrue(tamperResult.isFailure)
    }

    @Test
    fun `pin hasher verifies correct pin and rejects wrong pin`() {
        val hashed = PinHasher.hashPin("482910")
        assertTrue(PinHasher.verifyPin("482910", hashed.hashBase64, hashed.saltBase64))
        assertFalse(PinHasher.verifyPin("000000", hashed.hashBase64, hashed.saltBase64))
        assertFalse(PinHasher.verifyPin("12ab56", hashed.hashBase64, hashed.saltBase64))
    }

    @Test
    fun `unbalanced posting fails verification`() {
        val unbalanced = listOf(
            PostingEntity("p1", "j1", "ws1", "a", 100_000L, 0L),
            PostingEntity("p2", "j1", "ws1", "b", 0L, 90_000L)
        )
        assertFalse(LedgerCalculator.verifyPostingsBalanced(unbalanced))
    }

    @Test
    fun `financial calculators produce accurate offline results`() {
        val split = com.example.core.lab.FinancialCalculators.budget503020(10_000_000L)
        assertEquals(5_000_000L, split.needsMinor)
        assertEquals(3_000_000L, split.wantsMinor)
        assertEquals(2_000_000L, split.savingsMinor)

        val checkup = com.example.core.lab.FinancialCalculators.checkup(
            monthlyIncomeMinor = 10_000_000L,
            monthlyExpenseMinor = 5_000_000L,
            monthlyDebtMinor = 1_500_000L,
            liquidSavingsMinor = 45_000_000L
        )
        assertEquals(100, checkup.healthScore)

        val loanZero = com.example.core.lab.FinancialCalculators.loanAnnuity(12_000_000L, 0.0, 12)
        assertEquals(1_000_000L, loanZero.monthlyPaymentMinor)
        assertEquals(0L, loanZero.totalInterestMinor)

        val loan = com.example.core.lab.FinancialCalculators.loanAnnuity(100_000_000L, 12.0, 12)
        assertTrue(loan.monthlyPaymentMinor in 8_884_000L..8_886_000L)

        val ef = com.example.core.lab.FinancialCalculators.emergencyFund(5_000_000L, dependents = 2, isMarried = true, currentSavedMinor = 40_000_000L)
        assertEquals(12, ef.targetMonths)
        assertEquals(60_000_000L, ef.targetAmountMinor)
        assertEquals(20_000_000L, ef.gapMinor)
        assertFalse(ef.isReady)

        val inv = com.example.core.lab.FinancialCalculators.compoundInvestment(10_000_000L, 1_000_000L, 0.0, 2)
        assertEquals(34_000_000L, inv.futureValueMinor)
        assertEquals(0L, inv.estimatedGainMinor)

        val bep = com.example.core.lab.FinancialCalculators.breakEvenPoint(6_000_000L, 35_000L, 20_000L)
        assertTrue(bep.isValid)
        assertEquals(400L, bep.breakEvenUnits)
        assertEquals(14_000_000L, bep.breakEvenRevenueMinor)

        val bepInvalid = com.example.core.lab.FinancialCalculators.breakEvenPoint(6_000_000L, 15_000L, 20_000L)
        assertFalse(bepInvalid.isValid)

        val price = com.example.core.lab.FinancialCalculators.pricingFromMargin(65_000L, 35.0)
        assertEquals(100_000L, price.sellingPriceMinor)
        assertEquals(35_000L, price.profitPerUnitMinor)
    }

    @Test
    fun `rd sharia zakat covers all 5 types without hardcoded prices`() {
        val calc = com.example.core.lab.ShariaCalculator
        val fitrahType = com.example.core.lab.ZakatType.FITRAH
        val goldType = com.example.core.lab.ZakatType.GOLD
        val silverType = com.example.core.lab.ZakatType.SILVER
        val savingsType = com.example.core.lab.ZakatType.SAVINGS
        val tradeType = com.example.core.lab.ZakatType.TRADE

        // Fitrah: invalid 0 rejected; 4 × 2.5 = 10 kg; 3 × 2.5 = 7,5 kg; 2 × 3 = 6 kg
        assertTrue(calc.calculateZakat(fitrahType, peopleRaw = "0").isError)
        assertEquals("10 kg", calc.calculateZakat(fitrahType, peopleRaw = "4", fitrahMeasure = com.example.core.lab.FitrahMeasure.STANDARD_2_5).primaryValue)
        assertEquals("7,5 kg", calc.calculateZakat(fitrahType, peopleRaw = "3", fitrahMeasure = com.example.core.lab.FitrahMeasure.STANDARD_2_5).primaryValue)
        assertEquals("6 kg", calc.calculateZakat(fitrahType, peopleRaw = "2", fitrahMeasure = com.example.core.lab.FitrahMeasure.ALT_3_0).primaryValue)

        // Gold: below nisab, not yet haul, haul with & without optional price
        assertEquals("0 gram", calc.calculateZakat(goldType, amountRaw = "80", haulReached = true).primaryValue)
        val goldNoHaul = calc.calculateZakat(goldType, amountRaw = "100", haulReached = false)
        assertEquals("0 gram", goldNoHaul.primaryValue)
        assertTrue(goldNoHaul.detail.contains("2,50 gram"))
        assertEquals("2,50 gram", calc.calculateZakat(goldType, amountRaw = "100", haulReached = true).primaryValue)
        assertEquals("2,50 gram • Rp4.000.000", calc.calculateZakat(goldType, amountRaw = "100", pricePerGramRaw = "1.600.000", haulReached = true).primaryValue)

        // Silver: 595g nisab
        assertEquals("0 gram", calc.calculateZakat(silverType, amountRaw = "500", haulReached = true).primaryValue)
        assertEquals("15,00 gram", calc.calculateZakat(silverType, amountRaw = "600", haulReached = true).primaryValue)

        // Savings: gold price required
        assertTrue(calc.calculateZakat(savingsType, amountRaw = "200.000.000", pricePerGramRaw = "", haulReached = true).isError)
        assertEquals("Rp0", calc.calculateZakat(savingsType, amountRaw = "100.000.000", pricePerGramRaw = "1.500.000", haulReached = true).primaryValue)
        assertEquals("Rp5.000.000", calc.calculateZakat(savingsType, amountRaw = "200.000.000", pricePerGramRaw = "1.500.000", haulReached = true).primaryValue)

        // Trade: debt > assets rejected; net above nisab
        assertTrue(calc.calculateZakat(tradeType, amountRaw = "100.000.000", shortTermDebtRaw = "150.000.000", pricePerGramRaw = "1.500.000", haulReached = true).isError)
        assertEquals("Rp4.000.000", calc.calculateZakat(tradeType, amountRaw = "200.000.000", shortTermDebtRaw = "40.000.000", pricePerGramRaw = "1.500.000", haulReached = true).primaryValue)
    }

    @Test
    fun `rd sharia waris matches exact rational rules including umariyyatain mushtaraka aul radd`() {
        val calc = com.example.core.lab.ShariaCalculator
        val male = com.example.core.lab.DeceasedSex.MALE
        val female = com.example.core.lab.DeceasedSex.FEMALE

        // Will > 1/3 rejected
        val invalidWill = calc.validateEstate(
            com.example.core.lab.WarisEstateInput(male, grossEstateMinor = 300_000_000L, funeralCostMinor = 0L, debtsMinor = 0L, willMinor = 110_000_000L, otherPropertyMinor = 0L)
        )
        assertFalse(invalidWill.isValid)

        // Wife + Father + Mother (Umariyyatain): 1/4, 1/4, 1/2
        val umarWife = calc.calculateWaris(
            com.example.core.lab.WarisEstateInput(male, 120_000_000L, 0L, 0L, 0L, 0L),
            com.example.core.lab.WarisHeirsInput(spouses = 1, hasFather = true, hasMother = true)
        )
        assertTrue(umarWife.success)
        assertEquals("1/4", umarWife.rows.first { it.name == "Istri" }.fractionText)
        assertEquals("1/4", umarWife.rows.first { it.name == "Ibu" }.fractionText)
        assertEquals("1/2", umarWife.rows.first { it.name == "Ayah" }.fractionText)
        assertEquals(120_000_000L, umarWife.allocatedTotalMinor)

        // Husband + Father + Mother (Umariyyatain): 1/2, 1/6, 1/3
        val umarHusband = calc.calculateWaris(
            com.example.core.lab.WarisEstateInput(female, 60_000_000L, 0L, 0L, 0L, 0L),
            com.example.core.lab.WarisHeirsInput(spouses = 1, hasFather = true, hasMother = true)
        )
        assertTrue(umarHusband.success)
        assertEquals("1/2", umarHusband.rows.first { it.name == "Suami" }.fractionText)
        assertEquals("1/6", umarHusband.rows.first { it.name == "Ibu" }.fractionText)
        assertEquals("1/3", umarHusband.rows.first { it.name == "Ayah" }.fractionText)

        // Mushtaraka: deceased female, husband, mother, 2 maternal siblings, 1 full brother
        val mushtaraka = calc.calculateWaris(
            com.example.core.lab.WarisEstateInput(female, 180_000_000L, 0L, 0L, 0L, 0L),
            com.example.core.lab.WarisHeirsInput(spouses = 1, hasMother = true, maternalBrothers = 1, maternalSisters = 1, fullBrothers = 1)
        )
        assertTrue(mushtaraka.success)
        assertEquals("1/2", mushtaraka.rows.first { it.name == "Suami" }.fractionText)
        assertEquals("1/6", mushtaraka.rows.first { it.name == "Ibu" }.fractionText)
        assertEquals("2/9", mushtaraka.rows.first { it.name == "Saudara seibu" }.fractionText)
        assertEquals("1/9", mushtaraka.rows.first { it.name == "Saudara laki-laki kandung" }.fractionText)
        assertEquals(180_000_000L, mushtaraka.allocatedTotalMinor)

        // Aul: husband + 2 full sisters (1/2 + 2/3 = 7/6 -> 3/7 & 4/7)
        val aul = calc.calculateWaris(
            com.example.core.lab.WarisEstateInput(female, 70_000_000L, 0L, 0L, 0L, 0L),
            com.example.core.lab.WarisHeirsInput(spouses = 1, fullSisters = 2)
        )
        assertTrue(aul.success && aul.appliedAwl)
        assertEquals("3/7", aul.rows.first { it.name == "Suami" }.fractionText)
        assertEquals("4/7", aul.rows.first { it.name == "Saudara perempuan kandung" }.fractionText)
        assertEquals(70_000_000L, aul.allocatedTotalMinor)

        // Radd: mother + 1 daughter (1/6 + 1/2 -> 1/4 & 3/4)
        val radd = calc.calculateWaris(
            com.example.core.lab.WarisEstateInput(male, 100_000_000L, 0L, 0L, 0L, 0L),
            com.example.core.lab.WarisHeirsInput(hasMother = true, daughters = 1)
        )
        assertTrue(radd.success && radd.appliedRadd)
        assertEquals("1/4", radd.rows.first { it.name == "Ibu" }.fractionText)
        assertEquals("3/4", radd.rows.first { it.name == "Anak perempuan" }.fractionText)

        // Father fixed 1/6 + residue merged with 1 daughter (1/2 + 1/2)
        val mergedFather = calc.calculateWaris(
            com.example.core.lab.WarisEstateInput(male, 100_000_000L, 0L, 0L, 0L, 0L),
            com.example.core.lab.WarisHeirsInput(hasFather = true, daughters = 1)
        )
        assertTrue(mergedFather.success)
        assertEquals("1/2", mergedFather.rows.first { it.name == "Ayah" }.fractionText)
        assertEquals("1/2", mergedFather.rows.first { it.name == "Anak perempuan" }.fractionText)

        // Grandmothers blocked by mother; paternal grandmother blocked by father
        val blockedGrannies = calc.calculateWaris(
            com.example.core.lab.WarisEstateInput(male, 100_000_000L, 0L, 0L, 0L, 0L),
            com.example.core.lab.WarisHeirsInput(hasMother = true, hasGrandmaMaternal = true, hasGrandmaPaternal = true, sons = 1)
        )
        assertTrue(blockedGrannies.success)
        assertTrue(blockedGrannies.rows.none { it.name == "Nenek" })

        // Exact last-rupiah rounding for 3 sons on Rp100.000.000
        val exactRounding = calc.calculateWaris(
            com.example.core.lab.WarisEstateInput(male, 100_000_000L, 0L, 0L, 0L, 0L),
            com.example.core.lab.WarisHeirsInput(sons = 3)
        )
        assertTrue(exactRounding.success)
        val sonsRow = exactRounding.rows.first { it.name == "Anak laki-laki" }
        assertEquals(100_000_000L, sonsRow.totalAmountMinor)
        assertEquals(33_333_333L, sonsRow.perPersonMinor)
        assertEquals(1, sonsRow.extraRp1Count)
    }

    @Test
    fun `csv exporter writes UTF-8 BOM headers and sanitizes formula injection`() {
        val tz = TimeZone.getTimeZone("Asia/Jakarta")
        val ym = "2026-12"
        val (startUtc, _) = DateUtilsId.monthBoundsUtc(ym, tz)
        val ws = WorkspaceEntity("ws1", WorkspaceType.PERSONAL.name, "Pribadi", "IDR", startUtc)
        val acc = AccountEntity("a", "ws1", "BCA", AccountKind.BANK.name, "IDR", "la", startUtc)
        val cat = CategoryEntity("ce", "ws1", "Makan", CategoryType.EXPENSE.name, "restaurant", "#8B5908", "le")
        val tx = TransactionEntity(
            id = "t1",
            workspaceId = "ws1",
            type = TransactionType.EXPENSE.name,
            occurredAtUtc = startUtc + 1000,
            amountMinor = 50_000L,
            feeMinor = 0L,
            currency = "IDR",
            accountId = "a",
            toAccountId = null,
            categoryId = "ce",
            journalId = "j1",
            referenceTxId = null,
            source = "MANUAL",
            note = "=SUM(1,2)",
            status = "ACTIVE",
            revisionNumber = 1,
            createdAtUtc = startUtc,
            updatedAtUtc = startUtc
        )
        val snapshot = WorkspaceSnapshot(ws, listOf(acc), listOf(cat), emptyList(), emptyList(), emptyList(), listOf(tx), emptyMap(), ym)
        val bytes = com.example.core.export.CsvExporter.generateBytes(snapshot, tz)
        assertEquals(0xEF.toByte(), bytes[0])
        assertEquals(0xBB.toByte(), bytes[1])
        assertEquals(0xBF.toByte(), bytes[2])
        val text = com.example.core.export.CsvExporter.generateCsvText(snapshot, tz)
        assertTrue(text.contains("\"Tanggal\",\"Jenis\",\"Status\""))
        assertTrue(text.contains("\"'=SUM(1,2)\""))
        assertTrue(text.contains("50000"))
    }

    @Test
    fun `indonesian institutions catalog matches bank and e-wallet names`() {
        val bca = com.example.core.design.IndonesianInstitutions.matchByName("BCA Payroll", AccountKind.BANK)
        assertEquals("bca", bca?.id)
        val gopay = com.example.core.design.IndonesianInstitutions.matchByName("GoPay Utama", AccountKind.EWALLET)
        assertEquals("gopay", gopay?.id)
        val unknown = com.example.core.design.IndonesianInstitutions.matchByName("Koperasi Sejahtera", AccountKind.BANK)
        assertNull(unknown)
    }
}
