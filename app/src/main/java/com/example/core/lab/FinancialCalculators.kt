package com.example.core.lab

import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.roundToLong

enum class CalculatorType(val title: String, val shortLabel: String, val subtitle: String) {
    CHECKUP("Checkup Keuangan", "Checkup", "Skor sehat arus kas, cicilan & dana darurat"),
    CASHFLOW("Rasio Arus Kas", "Arus Kas", "Pemasukan dikurangi biaya tetap & variabel"),
    BUDGET_50_30_20("Aturan 50/30/20", "50/30/20", "Bagi gaji untuk kebutuhan, gaya hidup & tabungan"),
    LOAN("Simulasi Cicilan", "Cicilan", "Hitung angsuran bulanan anuitas & total bunga"),
    EMERGENCY_FUND("Dana Darurat", "Darurat", "Target aman sesuai status & jumlah tanggungan"),
    INVESTMENT("Investasi Majemuk", "Investasi", "Estimasi pertumbuhan rutin dengan bunga majemuk"),
    BEP("BEP Usaha", "BEP", "Titik impas unit & omzet minimum usaha"),
    PRICING("Harga Jual & Margin", "Harga Jual", "Tentukan harga jual dari HPP & target margin")
}

data class CheckupResult(
    val savingRatePct: Double,
    val debtRatioPct: Double,
    val emergencyMonths: Double,
    val healthScore: Int,
    val statusLabel: String,
    val notes: List<String>
)

data class CashflowCalcResult(
    val netSurplusMinor: Long,
    val fixedRatioPct: Double,
    val variableRatioPct: Double,
    val surplusRatioPct: Double
)

data class BudgetSplitResult(
    val needsMinor: Long,
    val wantsMinor: Long,
    val savingsMinor: Long
)

data class LoanCalcResult(
    val monthlyPaymentMinor: Long,
    val totalPaymentMinor: Long,
    val totalInterestMinor: Long
)

data class EmergencyFundResult(
    val targetMonths: Int,
    val targetAmountMinor: Long,
    val gapMinor: Long,
    val isReady: Boolean
)

data class InvestmentResult(
    val futureValueMinor: Long,
    val totalPrincipalMinor: Long,
    val estimatedGainMinor: Long
)

data class BepResult(
    val contributionPerUnitMinor: Long,
    val breakEvenUnits: Long,
    val breakEvenRevenueMinor: Long,
    val isValid: Boolean
)

data class PricingResult(
    val sellingPriceMinor: Long,
    val profitPerUnitMinor: Long,
    val effectiveMarginPct: Double,
    val effectiveMarkupPct: Double
)

/**
 * Pure offline financial calculators returning exact rounded integer Rupiah (Long).
 */
object FinancialCalculators {

    fun checkup(
        monthlyIncomeMinor: Long,
        monthlyExpenseMinor: Long,
        monthlyDebtMinor: Long,
        liquidSavingsMinor: Long
    ): CheckupResult {
        val inc = monthlyIncomeMinor.coerceAtLeast(1L)
        val exp = monthlyExpenseMinor.coerceAtLeast(0L)
        val debt = monthlyDebtMinor.coerceAtLeast(0L)
        val sav = liquidSavingsMinor.coerceAtLeast(0L)

        val surplus = inc - exp - debt
        val savingRate = (surplus.toDouble() / inc.toDouble()) * 100.0
        val debtRatio = (debt.toDouble() / inc.toDouble()) * 100.0
        val baseMonthlyNeed = (exp + debt).coerceAtLeast(1L)
        val emergencyMonths = sav.toDouble() / baseMonthlyNeed.toDouble()

        var score = 0
        val notes = mutableListOf<String>()

        score += when {
            savingRate >= 20.0 -> {
                notes.add("Rasio tabungan sehat (${formatPct(savingRate)} ≥ 20%).")
                40
            }
            savingRate >= 10.0 -> {
                notes.add("Rasio tabungan cukup (${formatPct(savingRate)}), dorong ke 20%.")
                28
            }
            savingRate >= 0.0 -> {
                notes.add("Surplus masih tipis (${formatPct(savingRate)}).")
                14
            }
            else -> {
                notes.add("Pengeluaran melebihi pemasukan bulanan.")
                0
            }
        }

        score += when {
            debtRatio <= 30.0 -> {
                notes.add("Beban cicilan aman (${formatPct(debtRatio)} ≤ 30%).")
                30
            }
            debtRatio <= 40.0 -> {
                notes.add("Cicilan mulai tinggi (${formatPct(debtRatio)}), tahan utang baru.")
                18
            }
            else -> {
                notes.add("Beban cicilan berat (${formatPct(debtRatio)} > 40%).")
                6
            }
        }

        score += when {
            emergencyMonths >= 6.0 -> {
                notes.add("Dana darurat ideal (${String.format("%.1f", emergencyMonths)} bulan).")
                30
            }
            emergencyMonths >= 3.0 -> {
                notes.add("Dana darurat dasar tercapai (${String.format("%.1f", emergencyMonths)} bulan).")
                20
            }
            else -> {
                notes.add("Dana darurat perlu ditambah (${String.format("%.1f", emergencyMonths)} bulan).")
                8
            }
        }

        val status = when {
            score >= 80 -> "Sangat Sehat"
            score >= 60 -> "Cukup Stabil"
            score >= 40 -> "Perlu Penataan"
            else -> "Waspada Arus Kas"
        }

        return CheckupResult(
            savingRatePct = savingRate,
            debtRatioPct = debtRatio,
            emergencyMonths = emergencyMonths,
            healthScore = score.coerceIn(0, 100),
            statusLabel = status,
            notes = notes
        )
    }

    fun cashflow(
        monthlyIncomeMinor: Long,
        fixedExpenseMinor: Long,
        variableExpenseMinor: Long
    ): CashflowCalcResult {
        val inc = monthlyIncomeMinor.coerceAtLeast(1L)
        val fix = fixedExpenseMinor.coerceAtLeast(0L)
        val vari = variableExpenseMinor.coerceAtLeast(0L)
        val surplus = monthlyIncomeMinor - fix - vari
        return CashflowCalcResult(
            netSurplusMinor = surplus,
            fixedRatioPct = (fix.toDouble() / inc.toDouble()) * 100.0,
            variableRatioPct = (vari.toDouble() / inc.toDouble()) * 100.0,
            surplusRatioPct = (surplus.toDouble() / inc.toDouble()) * 100.0
        )
    }

    fun budget503020(monthlyIncomeMinor: Long): BudgetSplitResult {
        val inc = monthlyIncomeMinor.coerceAtLeast(0L)
        val needs = (inc * 50L) / 100L
        val wants = (inc * 30L) / 100L
        val savings = inc - needs - wants // avoids rounding drift so total == 100%
        return BudgetSplitResult(needs, wants, savings)
    }

    fun loanAnnuity(
        principalMinor: Long,
        annualInterestPct: Double,
        tenorMonths: Int
    ): LoanCalcResult {
        val p = principalMinor.coerceAtLeast(0L).toDouble()
        val n = tenorMonths.coerceAtLeast(1)
        val r = (annualInterestPct.coerceAtLeast(0.0) / 100.0) / 12.0
        val monthly = if (r == 0.0) {
            p / n.toDouble()
        } else {
            val factor = (1.0 + r).pow(n.toDouble())
            p * (r * factor) / (factor - 1.0)
        }
        val monthlyRounded = monthly.roundToLong()
        val total = monthlyRounded * n.toLong()
        val interest = (total - principalMinor.coerceAtLeast(0L)).coerceAtLeast(0L)
        return LoanCalcResult(monthlyRounded, total, interest)
    }

    fun emergencyFund(
        monthlyExpenseMinor: Long,
        dependents: Int,
        isMarried: Boolean,
        currentSavedMinor: Long
    ): EmergencyFundResult {
        val dep = dependents.coerceAtLeast(0)
        val months = when {
            dep >= 2 -> 12
            isMarried || dep == 1 -> 9
            else -> 6
        }
        val target = monthlyExpenseMinor.coerceAtLeast(0L) * months.toLong()
        val gap = (target - currentSavedMinor.coerceAtLeast(0L)).coerceAtLeast(0L)
        return EmergencyFundResult(
            targetMonths = months,
            targetAmountMinor = target,
            gapMinor = gap,
            isReady = target > 0L && currentSavedMinor >= target
        )
    }

    fun compoundInvestment(
        initialMinor: Long,
        monthlyContributionMinor: Long,
        annualReturnPct: Double,
        years: Int
    ): InvestmentResult {
        val n = years.coerceAtLeast(1) * 12
        val r = (annualReturnPct.coerceAtLeast(0.0) / 100.0) / 12.0
        val pv = initialMinor.coerceAtLeast(0L).toDouble()
        val pmt = monthlyContributionMinor.coerceAtLeast(0L).toDouble()

        val fv = if (r == 0.0) {
            pv + pmt * n.toDouble()
        } else {
            val factor = (1.0 + r).pow(n.toDouble())
            pv * factor + pmt * ((factor - 1.0) / r)
        }
        val fvRounded = fv.roundToLong()
        val totalPrincipal = initialMinor.coerceAtLeast(0L) + monthlyContributionMinor.coerceAtLeast(0L) * n.toLong()
        return InvestmentResult(
            futureValueMinor = fvRounded,
            totalPrincipalMinor = totalPrincipal,
            estimatedGainMinor = (fvRounded - totalPrincipal).coerceAtLeast(0L)
        )
    }

    fun breakEvenPoint(
        fixedCostMinor: Long,
        sellingPricePerUnitMinor: Long,
        variableCostPerUnitMinor: Long
    ): BepResult {
        val contrib = sellingPricePerUnitMinor - variableCostPerUnitMinor
        if (contrib <= 0L || fixedCostMinor < 0L) {
            return BepResult(contrib, 0L, 0L, isValid = false)
        }
        val units = ceil(fixedCostMinor.toDouble() / contrib.toDouble()).toLong()
        val revenue = units * sellingPricePerUnitMinor
        return BepResult(contrib, units, revenue, isValid = true)
    }

    fun pricingFromMargin(
        hppMinor: Long,
        targetMarginPct: Double
    ): PricingResult {
        val hpp = hppMinor.coerceAtLeast(0L)
        val clampedMargin = targetMarginPct.coerceIn(0.0, 95.0)
        val denom = 1.0 - (clampedMargin / 100.0)
        val selling = if (denom <= 0.0) hpp else (hpp.toDouble() / denom).roundToLong()
        val profit = (selling - hpp).coerceAtLeast(0L)
        val effMargin = if (selling > 0L) (profit.toDouble() / selling.toDouble()) * 100.0 else 0.0
        val effMarkup = if (hpp > 0L) (profit.toDouble() / hpp.toDouble()) * 100.0 else 0.0
        return PricingResult(selling, profit, effMargin, effMarkup)
    }

    fun formatPct(value: Double): String = String.format("%.1f%%", value)
}
