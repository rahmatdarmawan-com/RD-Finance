package com.example.feature.lab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.common.CurrencyFormatter
import com.example.core.design.RdStickerCard
import com.example.core.lab.CalculatorType
import com.example.core.lab.FinancialCalculators
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdNegative
import com.example.ui.theme.RdNegativeContainer
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdPositive
import com.example.ui.theme.RdWarning
import com.example.ui.theme.RdWarningContainer
import com.example.ui.theme.TabularAmountStyle

@Composable
fun FinancialCalculatorsScreen(
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    var selected by remember { mutableStateOf(CalculatorType.CHECKUP) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LabSubHeader(
                title = "Financial Lab",
                subtitle = "8 kalkulator keuangan 100% offline",
                onBack = onBack
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CalculatorType.entries) { type ->
                    val active = type == selected
                    FilterChip(
                        selected = active,
                        onClick = { selected = type },
                        label = { Text(type.shortLabel, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RdLime,
                            selectedLabelColor = ForestInk
                        ),
                        border = BorderStroke(1.25.dp, if (active) ForestInk else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.testTag("calc_chip_${type.name.lowercase()}")
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(selected.title, style = MaterialTheme.typography.titleLarge, color = ForestInk)
                Text(selected.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        item {
            when (selected) {
                CalculatorType.CHECKUP -> CheckupCalculatorCard()
                CalculatorType.CASHFLOW -> CashflowCalculatorCard()
                CalculatorType.BUDGET_50_30_20 -> Budget503020Card()
                CalculatorType.LOAN -> LoanCalculatorCard()
                CalculatorType.EMERGENCY_FUND -> EmergencyFundCard()
                CalculatorType.INVESTMENT -> InvestmentCalculatorCard()
                CalculatorType.BEP -> BepCalculatorCard()
                CalculatorType.PRICING -> PricingCalculatorCard()
            }
        }
    }
}

@Composable
private fun NumericField(label: String, value: String, isDecimal: Boolean = false, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            onValueChange(if (isDecimal) raw.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.') else raw.filter(Char::isDigit))
        },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = if (isDecimal) KeyboardType.Decimal else KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun MetricRow(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = ForestInk.copy(alpha = 0.8f))
        Text(
            value,
            style = (if (highlight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall)
                .copy(fontWeight = FontWeight.Bold)
                .merge(TabularAmountStyle),
            color = ForestInk
        )
    }
}

@Composable
private fun CheckupCalculatorCard() {
    var income by remember { mutableStateOf("10000000") }
    var expense by remember { mutableStateOf("5500000") }
    var debt by remember { mutableStateOf("1500000") }
    var savings by remember { mutableStateOf("35000000") }
    val res = FinancialCalculators.checkup(
        income.toLongOrNull() ?: 0L,
        expense.toLongOrNull() ?: 0L,
        debt.toLongOrNull() ?: 0L,
        savings.toLongOrNull() ?: 0L
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RdStickerCard(containerColor = RdPaper, shadowOffset = 2.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NumericField("Pemasukan Bulanan (Rp)", income) { income = it }
                NumericField("Pengeluaran Hidup Bulanan (Rp)", expense) { expense = it }
                NumericField("Total Cicilan Bulanan (Rp)", debt) { debt = it }
                NumericField("Tabungan Likuid / Darurat (Rp)", savings) { savings = it }
            }
        }
        RdStickerCard(containerColor = RdLime, shadowOffset = 3.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Skor Kesehatan", style = MaterialTheme.typography.titleMedium, color = ForestInk)
                    Surface(shape = RoundedCornerShape(999.dp), color = ForestInk) {
                        Text(
                            "${res.healthScore}/100 • ${res.statusLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = RdLime,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { res.healthScore / 100f },
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(99.dp)),
                    color = ForestInk,
                    trackColor = RdPaper
                )
                MetricRow("Rasio Tabungan", FinancialCalculators.formatPct(res.savingRatePct))
                MetricRow("Rasio Cicilan", FinancialCalculators.formatPct(res.debtRatioPct))
                MetricRow("Ketahanan Dana Darurat", "${String.format("%.1f", res.emergencyMonths)} bulan")
                res.notes.forEach { n ->
                    Text("• $n", style = MaterialTheme.typography.bodySmall, color = ForestInk)
                }
            }
        }
    }
}

@Composable
private fun CashflowCalculatorCard() {
    var income by remember { mutableStateOf("8000000") }
    var fixed by remember { mutableStateOf("3500000") }
    var variable by remember { mutableStateOf("2500000") }
    val res = FinancialCalculators.cashflow(
        income.toLongOrNull() ?: 0L,
        fixed.toLongOrNull() ?: 0L,
        variable.toLongOrNull() ?: 0L
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RdStickerCard(containerColor = RdPaper, shadowOffset = 2.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NumericField("Total Pemasukan (Rp)", income) { income = it }
                NumericField("Biaya Tetap (Kos, Listrik, Cicilan)", fixed) { fixed = it }
                NumericField("Biaya Variabel (Makan, Transport, Hiburan)", variable) { variable = it }
            }
        }
        RdStickerCard(containerColor = if (res.netSurplusMinor >= 0) RdMint else RdNegativeContainer, shadowOffset = 3.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricRow("Surplus / Defisit Bersih", CurrencyFormatter.formatIdr(res.netSurplusMinor), highlight = true)
                MetricRow("Porsi Biaya Tetap", FinancialCalculators.formatPct(res.fixedRatioPct))
                MetricRow("Porsi Biaya Variabel", FinancialCalculators.formatPct(res.variableRatioPct))
                MetricRow("Porsi Sisa", FinancialCalculators.formatPct(res.surplusRatioPct))
            }
        }
    }
}

@Composable
private fun Budget503020Card() {
    var income by remember { mutableStateOf("7500000") }
    val res = FinancialCalculators.budget503020(income.toLongOrNull() ?: 0L)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RdStickerCard(containerColor = RdPaper, shadowOffset = 2.dp) {
            Column(Modifier.padding(16.dp)) {
                NumericField("Penghasilan Bersih Bulanan (Rp)", income) { income = it }
            }
        }
        RdStickerCard(containerColor = RdLime, shadowOffset = 3.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricRow("50% Kebutuhan Pokok", CurrencyFormatter.formatIdr(res.needsMinor), highlight = true)
                MetricRow("30% Keinginan & Gaya Hidup", CurrencyFormatter.formatIdr(res.wantsMinor))
                MetricRow("20% Tabungan & Investasi", CurrencyFormatter.formatIdr(res.savingsMinor))
            }
        }
    }
}

@Composable
private fun LoanCalculatorCard() {
    var principal by remember { mutableStateOf("250000000") }
    var rate by remember { mutableStateOf("8.5") }
    var tenor by remember { mutableStateOf("120") }
    val res = FinancialCalculators.loanAnnuity(
        principal.toLongOrNull() ?: 0L,
        rate.toDoubleOrNull() ?: 0.0,
        tenor.toIntOrNull() ?: 1
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RdStickerCard(containerColor = RdPaper, shadowOffset = 2.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NumericField("Pokok Pinjaman (Rp)", principal) { principal = it }
                NumericField("Bunga Efektif per Tahun (%)", rate, isDecimal = true) { rate = it }
                NumericField("Tenor (Bulan)", tenor) { tenor = it }
            }
        }
        RdStickerCard(containerColor = RdMint, shadowOffset = 3.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricRow("Cicilan per Bulan", CurrencyFormatter.formatIdr(res.monthlyPaymentMinor), highlight = true)
                MetricRow("Total Pembayaran", CurrencyFormatter.formatIdr(res.totalPaymentMinor))
                MetricRow("Total Bunga", CurrencyFormatter.formatIdr(res.totalInterestMinor))
            }
        }
    }
}

@Composable
private fun EmergencyFundCard() {
    var expense by remember { mutableStateOf("4500000") }
    var dependents by remember { mutableStateOf("0") }
    var married by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf("10000000") }
    val res = FinancialCalculators.emergencyFund(
        expense.toLongOrNull() ?: 0L,
        dependents.toIntOrNull() ?: 0,
        married,
        saved.toLongOrNull() ?: 0L
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RdStickerCard(containerColor = RdPaper, shadowOffset = 2.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NumericField("Pengeluaran Wajib Bulanan (Rp)", expense) { expense = it }
                NumericField("Jumlah Tanggungan", dependents) { dependents = it }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Sudah Menikah?", style = MaterialTheme.typography.bodyMedium, color = ForestInk)
                    Switch(checked = married, onCheckedChange = { married = it })
                }
                NumericField("Dana Darurat Saat Ini (Rp)", saved) { saved = it }
            }
        }
        RdStickerCard(containerColor = if (res.isReady) RdLime else RdWarningContainer, shadowOffset = 3.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricRow("Target Aman (${res.targetMonths} bulan)", CurrencyFormatter.formatIdr(res.targetAmountMinor), highlight = true)
                MetricRow(
                    if (res.isReady) "Status" else "Kekurangan",
                    if (res.isReady) "Sudah Tercukupi ✓" else CurrencyFormatter.formatIdr(res.gapMinor)
                )
            }
        }
    }
}

@Composable
private fun InvestmentCalculatorCard() {
    var initial by remember { mutableStateOf("5000000") }
    var monthly by remember { mutableStateOf("1000000") }
    var rate by remember { mutableStateOf("9") }
    var years by remember { mutableStateOf("10") }
    val res = FinancialCalculators.compoundInvestment(
        initial.toLongOrNull() ?: 0L,
        monthly.toLongOrNull() ?: 0L,
        rate.toDoubleOrNull() ?: 0.0,
        years.toIntOrNull() ?: 1
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RdStickerCard(containerColor = RdPaper, shadowOffset = 2.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NumericField("Modal Awal (Rp)", initial) { initial = it }
                NumericField("Setoran Rutin Bulanan (Rp)", monthly) { monthly = it }
                NumericField("Estimasi Imbal Hasil / Tahun (%)", rate, isDecimal = true) { rate = it }
                NumericField("Jangka Waktu (Tahun)", years) { years = it }
            }
        }
        RdStickerCard(containerColor = RdLime, shadowOffset = 3.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricRow("Estimasi Nilai Akhir", CurrencyFormatter.formatIdr(res.futureValueMinor), highlight = true)
                MetricRow("Total Modal Disetor", CurrencyFormatter.formatIdr(res.totalPrincipalMinor))
                MetricRow("Estimasi Hasil Majemuk", CurrencyFormatter.formatIdr(res.estimatedGainMinor))
            }
        }
    }
}

@Composable
private fun BepCalculatorCard() {
    var fixed by remember { mutableStateOf("6000000") }
    var price by remember { mutableStateOf("35000") }
    var variable by remember { mutableStateOf("20000") }
    val res = FinancialCalculators.breakEvenPoint(
        fixed.toLongOrNull() ?: 0L,
        price.toLongOrNull() ?: 0L,
        variable.toLongOrNull() ?: 0L
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RdStickerCard(containerColor = RdPaper, shadowOffset = 2.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NumericField("Biaya Tetap Bulanan (Rp)", fixed) { fixed = it }
                NumericField("Harga Jual per Unit (Rp)", price) { price = it }
                NumericField("Biaya Variabel / HPP per Unit (Rp)", variable) { variable = it }
            }
        }
        RdStickerCard(containerColor = if (res.isValid) RdMint else RdNegativeContainer, shadowOffset = 3.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!res.isValid) {
                    Text("Harga jual harus lebih besar dari biaya variabel per unit.", color = RdNegative, style = MaterialTheme.typography.bodySmall)
                } else {
                    MetricRow("Margin Kontribusi / Unit", CurrencyFormatter.formatIdr(res.contributionPerUnitMinor))
                    MetricRow("Titik Impas (Unit)", "${res.breakEvenUnits} unit", highlight = true)
                    MetricRow("Omzet Minimum BEP", CurrencyFormatter.formatIdr(res.breakEvenRevenueMinor))
                }
            }
        }
    }
}

@Composable
private fun PricingCalculatorCard() {
    var hpp by remember { mutableStateOf("25000") }
    var margin by remember { mutableStateOf("35") }
    val res = FinancialCalculators.pricingFromMargin(
        hpp.toLongOrNull() ?: 0L,
        margin.toDoubleOrNull() ?: 0.0
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RdStickerCard(containerColor = RdPaper, shadowOffset = 2.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NumericField("HPP / Biaya Produksi per Unit (Rp)", hpp) { hpp = it }
                NumericField("Target Margin Kotor (%)", margin, isDecimal = true) { margin = it }
            }
        }
        RdStickerCard(containerColor = RdLime, shadowOffset = 3.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricRow("Rekomendasi Harga Jual", CurrencyFormatter.formatIdr(res.sellingPriceMinor), highlight = true)
                MetricRow("Laba Kotor per Unit", CurrencyFormatter.formatIdr(res.profitPerUnitMinor))
                MetricRow("Margin Efektif", FinancialCalculators.formatPct(res.effectiveMarginPct))
                MetricRow("Setara Markup", FinancialCalculators.formatPct(res.effectiveMarkupPct))
            }
        }
    }
}
